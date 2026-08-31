package com.resolveai.sla;

import com.resolveai.outbox.DomainEventPublisher;
import com.resolveai.outbox.OutboxService;
import com.resolveai.team.TeamMember;
import com.resolveai.team.TeamMemberRepository;
import com.resolveai.ticket.Ticket;
import com.resolveai.ticket.TicketRepository;
import com.resolveai.ticket.TicketSlaEvent;
import com.resolveai.ticket.TicketSlaEventRepository;
import com.resolveai.ticket.TicketStateMachine;
import com.resolveai.ticket.TicketStatus;
import com.resolveai.user.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Owns the SLA clock: deadline computation (continuous or business-hours), pause accounting while a
 * ticket waits on the customer, warning/breach detection, and escalation.
 */
@Service
public class SlaService {

    private static final Logger log = LoggerFactory.getLogger(SlaService.class);

    public static final String ON_TRACK = "ON_TRACK";
    public static final String AT_RISK = "AT_RISK";
    public static final String BREACHED = "BREACHED";
    public static final String PAUSED = "PAUSED";
    public static final String MET = "MET";

    private static final String FIRST_RESPONSE = "FIRST_RESPONSE";
    private static final String RESOLUTION = "RESOLUTION";

    private final SlaPolicyRepository policyRepository;
    private final TicketRepository ticketRepository;
    private final TicketSlaEventRepository slaEventRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final OutboxService outboxService;
    private final DomainEventPublisher eventPublisher;

    public SlaService(SlaPolicyRepository policyRepository,
                      TicketRepository ticketRepository,
                      TicketSlaEventRepository slaEventRepository,
                      TeamMemberRepository teamMemberRepository,
                      OutboxService outboxService,
                      DomainEventPublisher eventPublisher) {
        this.policyRepository = policyRepository;
        this.ticketRepository = ticketRepository;
        this.slaEventRepository = slaEventRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.outboxService = outboxService;
        this.eventPublisher = eventPublisher;
    }

    public SlaPolicy resolvePolicy(Ticket ticket) {
        String tier = ticket.getOrganization() != null ? ticket.getOrganization().getTier() : "STANDARD";
        List<SlaPolicy> matches = policyRepository.findBestMatch(
                ticket.getPriority().name(),
                ticket.getCategory(),
                tier
        );
        return matches.isEmpty() ? defaultPolicy() : matches.getFirst();
    }

    /** Stamps first-response and resolution deadlines onto a freshly created ticket. */
    public void applyDeadlines(Ticket ticket, SlaPolicy policy) {
        applyDeadlinesFrom(ticket, policy, Instant.now());
    }

    /**
     * Computes both deadlines by advancing {@code start} through the policy's clock. Business-hours
     * policies consume only working minutes, so a Friday-evening ticket is not silently breached
     * over the weekend.
     */
    public void applyDeadlinesFrom(Ticket ticket, SlaPolicy policy, Instant start) {
        ticket.setSlaPolicy(policy);
        ticket.setFirstResponseDeadline(advance(policy, start, policy.getFirstResponseMinutes()));
        ticket.setResolutionDeadline(advance(policy, start, policy.getResolutionMinutes()));
        if (ticket.getFirstResponseAt() == null) {
            ticket.setSlaFirstResponseStatus(ON_TRACK);
        }
        if (ticket.getResolvedAt() == null) {
            ticket.setSlaResolutionStatus(ON_TRACK);
        }
    }

    /**
     * Recomputes deadlines after the policy inputs change (priority, category, tier). Measured from
     * the original creation time and shifted by time already banked as paused, so a re-prioritised
     * ticket keeps whatever grace its pauses earned it.
     */
    public void recomputeDeadlines(Ticket ticket) {
        SlaPolicy policy = resolvePolicy(ticket);
        applyDeadlinesFrom(ticket, policy, ticket.getCreatedAt());
        long bankedMillis = ticket.getSlaPausedMillis();
        if (bankedMillis > 0) {
            shiftDeadlines(ticket, Duration.ofMillis(bankedMillis));
        }
    }

    /** Advances {@code minutes} on whichever clock the policy uses. */
    private Instant advance(SlaPolicy policy, Instant start, int minutes) {
        BusinessHoursCalculator calculator = calculatorFor(policy);
        return calculator != null
                ? calculator.addWorkingMinutes(start, minutes)
                : start.plusSeconds(minutes * 60L);
    }

    private BusinessHoursCalculator calculatorFor(SlaPolicy policy) {
        if (policy == null || !policy.isBusinessHoursOnly() || policy.getBusinessCalendar() == null) {
            return null;
        }
        try {
            return policy.getBusinessCalendar().toCalculator();
        } catch (RuntimeException e) {
            // A malformed calendar must not block ticket creation; fall back to the continuous clock.
            log.warn("SLA policy {} has an unusable business calendar; using continuous clock",
                    policy.getId(), e);
            return null;
        }
    }

    @Transactional
    public void recordEvent(Ticket ticket, String eventType, String slaType, String idempotencyKey) {
        if (slaEventRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
            return;
        }
        TicketSlaEvent event = new TicketSlaEvent();
        event.setTicket(ticket);
        event.setEventType(eventType);
        event.setSlaType(slaType);
        event.setIdempotencyKey(idempotencyKey);
        slaEventRepository.save(event);
        outboxService.enqueue("SLA_" + eventType, "Ticket", ticket.getId(),
                Map.of("ticketId", ticket.getId(), "eventType", eventType, "slaType", slaType));
    }

    // ---------------------------------------------------------------- pause / resume

    /**
     * Stops the SLA clock. Called when a ticket moves to WAITING_FOR_CUSTOMER: time spent waiting on
     * the customer is not time the support team can be held to.
     */
    public void pauseClock(Ticket ticket) {
        if (ticket.getSlaPausedAt() != null) {
            return;
        }
        ticket.setSlaPausedAt(Instant.now());
        if (ticket.getFirstResponseAt() == null) {
            ticket.setSlaFirstResponseStatus(PAUSED);
        }
        if (ticket.getResolvedAt() == null) {
            ticket.setSlaResolutionStatus(PAUSED);
        }
    }

    /**
     * Restarts the SLA clock and pushes both outstanding deadlines out by however long it was
     * stopped. Without this shift a paused ticket comes back already breached.
     */
    public void resumeClock(Ticket ticket) {
        Instant pausedAt = ticket.getSlaPausedAt();
        if (pausedAt == null) {
            return;
        }
        Duration paused = Duration.between(pausedAt, Instant.now());
        if (paused.isNegative()) {
            paused = Duration.ZERO;
        }
        shiftDeadlines(ticket, paused);
        ticket.setSlaPausedMillis(ticket.getSlaPausedMillis() + paused.toMillis());
        ticket.setSlaPausedAt(null);
        if (PAUSED.equals(ticket.getSlaFirstResponseStatus())) {
            ticket.setSlaFirstResponseStatus(ON_TRACK);
        }
        if (PAUSED.equals(ticket.getSlaResolutionStatus())) {
            ticket.setSlaResolutionStatus(ON_TRACK);
        }
    }

    /** Extends outstanding deadlines by {@code amount}; already-met deadlines stay frozen. */
    private void shiftDeadlines(Ticket ticket, Duration amount) {
        if (amount.isZero() || amount.isNegative()) {
            return;
        }
        if (ticket.getFirstResponseDeadline() != null && ticket.getFirstResponseAt() == null) {
            ticket.setFirstResponseDeadline(ticket.getFirstResponseDeadline().plus(amount));
        }
        if (ticket.getResolutionDeadline() != null && ticket.getResolvedAt() == null) {
            ticket.setResolutionDeadline(ticket.getResolutionDeadline().plus(amount));
        }
    }

    // ---------------------------------------------------------------- periodic evaluation

    /**
     * Evaluates one ticket by id in its own transaction. The scheduler calls this so each ticket is
     * loaded with its SLA graph attached and a failure on one cannot roll back the rest of a sweep.
     */
    @Transactional
    public void checkTicketSla(UUID ticketId) {
        ticketRepository.findByIdWithSlaContext(ticketId).ifPresent(this::checkTicketSla);
    }

    @Transactional
    public void checkTicketSla(Ticket ticket) {
        if (ticket.getStatus() == TicketStatus.CLOSED || ticket.getStatus() == TicketStatus.DUPLICATE) {
            return;
        }
        // The sweep runs every minute against every open ticket, so it writes only when something
        // actually moved. Saving unconditionally would bump @Version on the whole backlog each tick
        // and collide with concurrent edits for no reason.
        Snapshot before = Snapshot.of(ticket);

        if (ticket.getStatus() == TicketStatus.WAITING_FOR_CUSTOMER) {
            // The clock is stopped; nothing can drift while we wait on the customer.
            pauseClock(ticket);
            saveIfChanged(ticket, before);
            return;
        }
        // A ticket that left WAITING_FOR_CUSTOMER by some path that skipped the transition handler
        // still needs its clock restarted before we judge it.
        resumeClock(ticket);

        Instant now = Instant.now();
        checkDeadline(ticket, now, ticket.getFirstResponseDeadline(), ticket.getFirstResponseAt(),
                FIRST_RESPONSE, ticket::setSlaFirstResponseStatus);
        checkDeadline(ticket, now, ticket.getResolutionDeadline(), ticket.getResolvedAt(),
                RESOLUTION, ticket::setSlaResolutionStatus);
        saveIfChanged(ticket, before);
    }

    private void saveIfChanged(Ticket ticket, Snapshot before) {
        if (!before.equals(Snapshot.of(ticket))) {
            ticketRepository.save(ticket);
        }
    }

    /** The fields an SLA evaluation can touch, so a no-op sweep can skip the write. */
    private record Snapshot(String firstResponseStatus, String resolutionStatus,
                            Instant firstResponseDeadline, Instant resolutionDeadline,
                            Instant pausedAt, long pausedMillis,
                            Instant escalatedAt, int escalationLevel, TicketStatus status) {

        static Snapshot of(Ticket ticket) {
            return new Snapshot(
                    ticket.getSlaFirstResponseStatus(),
                    ticket.getSlaResolutionStatus(),
                    ticket.getFirstResponseDeadline(),
                    ticket.getResolutionDeadline(),
                    ticket.getSlaPausedAt(),
                    ticket.getSlaPausedMillis(),
                    ticket.getEscalatedAt(),
                    ticket.getEscalationLevel(),
                    ticket.getStatus());
        }
    }

    private void checkDeadline(Ticket ticket, Instant now, Instant deadline, Instant completedAt,
                               String slaType, Consumer<String> statusSetter) {
        if (deadline == null) {
            return;
        }
        if (completedAt != null) {
            // Freeze the outcome once the obligation is discharged.
            statusSetter.accept(completedAt.isAfter(deadline) ? BREACHED : MET);
            return;
        }
        SlaPolicy policy = ticket.getSlaPolicy() != null ? ticket.getSlaPolicy() : defaultPolicy();

        if (now.isAfter(deadline)) {
            statusSetter.accept(BREACHED);
            recordEvent(ticket, "BREACHED", slaType, ticket.getId() + ":" + slaType + ":BREACHED");
            maybeEscalate(ticket, now, deadline, policy, slaType);
            return;
        }

        long totalMinutes = FIRST_RESPONSE.equals(slaType)
                ? policy.getFirstResponseMinutes()
                : policy.getResolutionMinutes();
        if (totalMinutes <= 0) {
            return;
        }
        long remainingMinutes = Duration.between(now, deadline).toMinutes();
        double consumedPercent = (double) (totalMinutes - remainingMinutes) / totalMinutes * 100;
        if (consumedPercent >= policy.getWarningThresholdPercent()) {
            statusSetter.accept(AT_RISK);
            recordEvent(ticket, "WARNING", slaType, ticket.getId() + ":" + slaType + ":WARNING");
        }
    }

    /**
     * Escalates a breached ticket once the policy's escalation grace period has also elapsed, and
     * tells the people who can act on it. Escalation fires at most once per ticket per SLA type.
     */
    private void maybeEscalate(Ticket ticket, Instant now, Instant deadline,
                               SlaPolicy policy, String slaType) {
        Instant escalateAfter = deadline.plusSeconds(Math.max(policy.getEscalationMinutes(), 0) * 60L);
        if (now.isBefore(escalateAfter)) {
            return;
        }
        String key = ticket.getId() + ":" + slaType + ":ESCALATED";
        if (slaEventRepository.findByIdempotencyKey(key).isPresent()) {
            return;
        }
        recordEvent(ticket, "ESCALATED", slaType, key);

        if (TicketStateMachine.canTransition(ticket.getStatus(), TicketStatus.ESCALATED)) {
            ticket.setStatus(TicketStatus.ESCALATED);
        }
        ticket.setEscalatedAt(now);
        ticket.setEscalationLevel(ticket.getEscalationLevel() + 1);

        String title = "SLA breach escalated: " + ticket.getTicketKey();
        String body = slaType.replace('_', ' ').toLowerCase()
                + " target missed on " + ticket.getTicketKey() + " (" + ticket.getPriority() + ")";
        for (UUID recipient : escalationRecipients(ticket)) {
            eventPublisher.publish("SLA_ESCALATED", "Ticket", ticket.getId(), recipient, title, body,
                    Map.of("ticketId", ticket.getId().toString(),
                            "ticketKey", ticket.getTicketKey(),
                            "slaType", slaType));
        }
    }

    /** Team leads first; if the team has none, everyone active on it, plus the assigned engineer. */
    private Set<UUID> escalationRecipients(Ticket ticket) {
        Set<UUID> recipients = new LinkedHashSet<>();
        if (ticket.getAssignedTeam() != null) {
            List<TeamMember> members = teamMemberRepository.findByTeamId(ticket.getAssignedTeam().getId());
            members.stream()
                    .filter(TeamMember::isLead)
                    .map(m -> m.getUser().getId())
                    .forEach(recipients::add);
            if (recipients.isEmpty()) {
                members.stream()
                        .map(TeamMember::getUser)
                        .filter(User::isActive)
                        .map(User::getId)
                        .forEach(recipients::add);
            }
        }
        if (ticket.getAssignedEngineer() != null) {
            recipients.add(ticket.getAssignedEngineer().getId());
        }
        return recipients;
    }

    private SlaPolicy defaultPolicy() {
        SlaPolicy policy = new SlaPolicy();
        policy.setFirstResponseMinutes(60);
        policy.setResolutionMinutes(480);
        policy.setWarningThresholdPercent(80);
        policy.setEscalationMinutes(30);
        return policy;
    }
}
