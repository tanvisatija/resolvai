package com.resolveai.sla;

import com.resolveai.outbox.DomainEventPublisher;
import com.resolveai.outbox.OutboxService;
import com.resolveai.team.TeamMemberRepository;
import com.resolveai.ticket.Ticket;
import com.resolveai.ticket.TicketPriority;
import com.resolveai.ticket.TicketRepository;
import com.resolveai.ticket.TicketSlaEventRepository;
import com.resolveai.ticket.TicketStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Covers the SLA clock: pausing while a ticket waits on the customer, and the deadline shift on
 * resume that keeps a long wait from turning into a false breach.
 */
class SlaClockTest {

    private SlaService slaService;
    private TicketSlaEventRepository slaEventRepository;

    @BeforeEach
    void setUp() {
        SlaPolicyRepository policyRepository = mock(SlaPolicyRepository.class);
        TicketRepository ticketRepository = mock(TicketRepository.class);
        slaEventRepository = mock(TicketSlaEventRepository.class);
        TeamMemberRepository teamMemberRepository = mock(TeamMemberRepository.class);
        OutboxService outboxService = mock(OutboxService.class);
        DomainEventPublisher eventPublisher = mock(DomainEventPublisher.class);

        when(slaEventRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

        slaService = new SlaService(policyRepository, ticketRepository, slaEventRepository,
                teamMemberRepository, outboxService, eventPublisher);
    }

    private static Ticket ticketWithDeadlines(Instant firstResponse, Instant resolution) {
        Ticket ticket = new Ticket();
        ticket.setId(UUID.randomUUID());
        ticket.setTicketKey("TCK-TEST");
        ticket.setPriority(TicketPriority.HIGH);
        ticket.setStatus(TicketStatus.IN_PROGRESS);
        ticket.setFirstResponseDeadline(firstResponse);
        ticket.setResolutionDeadline(resolution);
        return ticket;
    }

    private static SlaPolicy policy(int firstResponseMinutes, int resolutionMinutes) {
        SlaPolicy policy = new SlaPolicy();
        policy.setName("test");
        policy.setFirstResponseMinutes(firstResponseMinutes);
        policy.setResolutionMinutes(resolutionMinutes);
        policy.setWarningThresholdPercent(80);
        policy.setEscalationMinutes(30);
        return policy;
    }

    @Test
    void pauseMarksBothClocksStopped() {
        Ticket ticket = ticketWithDeadlines(Instant.now().plusSeconds(1800), Instant.now().plusSeconds(7200));

        slaService.pauseClock(ticket);

        assertNotNull(ticket.getSlaPausedAt());
        assertEquals(SlaService.PAUSED, ticket.getSlaFirstResponseStatus());
        assertEquals(SlaService.PAUSED, ticket.getSlaResolutionStatus());
    }

    @Test
    void pauseIsIdempotent() {
        Ticket ticket = ticketWithDeadlines(Instant.now().plusSeconds(1800), Instant.now().plusSeconds(7200));

        slaService.pauseClock(ticket);
        Instant firstPause = ticket.getSlaPausedAt();
        slaService.pauseClock(ticket);

        assertEquals(firstPause, ticket.getSlaPausedAt(), "second pause must not restart the stopwatch");
    }

    @Test
    void resumePushesDeadlinesOutByTheTimeSpentWaiting() {
        Instant firstResponseDeadline = Instant.now().plusSeconds(1800);
        Instant resolutionDeadline = Instant.now().plusSeconds(7200);
        Ticket ticket = ticketWithDeadlines(firstResponseDeadline, resolutionDeadline);

        // Simulate a two-hour wait on the customer.
        ticket.setSlaPausedAt(Instant.now().minus(Duration.ofHours(2)));
        ticket.setSlaFirstResponseStatus(SlaService.PAUSED);
        ticket.setSlaResolutionStatus(SlaService.PAUSED);

        slaService.resumeClock(ticket);

        Duration firstResponseShift = Duration.between(firstResponseDeadline, ticket.getFirstResponseDeadline());
        Duration resolutionShift = Duration.between(resolutionDeadline, ticket.getResolutionDeadline());
        assertEquals(120, firstResponseShift.toMinutes());
        assertEquals(120, resolutionShift.toMinutes());
        assertNull(ticket.getSlaPausedAt());
        assertEquals(SlaService.ON_TRACK, ticket.getSlaFirstResponseStatus());
        assertEquals(SlaService.ON_TRACK, ticket.getSlaResolutionStatus());
        assertTrue(ticket.getSlaPausedMillis() >= Duration.ofHours(2).toMillis() - 1000,
                "the pause should be banked for later recomputation");
    }

    @Test
    void resumeDoesNotMoveADeadlineThatHasAlreadyBeenMet() {
        Instant firstResponseDeadline = Instant.now().plusSeconds(1800);
        Instant resolutionDeadline = Instant.now().plusSeconds(7200);
        Ticket ticket = ticketWithDeadlines(firstResponseDeadline, resolutionDeadline);
        ticket.setFirstResponseAt(Instant.now().minusSeconds(60));
        ticket.setSlaPausedAt(Instant.now().minus(Duration.ofHours(2)));

        slaService.resumeClock(ticket);

        assertEquals(firstResponseDeadline, ticket.getFirstResponseDeadline(),
                "an answered first response is settled and must not drift");
        assertEquals(120, Duration.between(resolutionDeadline, ticket.getResolutionDeadline()).toMinutes());
    }

    @Test
    void resumeOnARunningClockIsANoOp() {
        Instant resolutionDeadline = Instant.now().plusSeconds(7200);
        Ticket ticket = ticketWithDeadlines(Instant.now().plusSeconds(1800), resolutionDeadline);

        slaService.resumeClock(ticket);

        assertEquals(resolutionDeadline, ticket.getResolutionDeadline());
        assertEquals(0, ticket.getSlaPausedMillis());
    }

    @Test
    void aLongCustomerWaitNoLongerBreachesOnReturn() {
        // A one-hour first-response target, paused almost immediately, waited on for a day.
        Ticket ticket = ticketWithDeadlines(Instant.now().plusSeconds(3540), Instant.now().plusSeconds(28_800));
        ticket.setSlaPolicy(policy(60, 480));
        slaService.pauseClock(ticket);
        ticket.setSlaPausedAt(Instant.now().minus(Duration.ofDays(1)));

        slaService.resumeClock(ticket);
        slaService.checkTicketSla(ticket);

        assertEquals(SlaService.ON_TRACK, ticket.getSlaFirstResponseStatus(),
                "time spent waiting on the customer must not count against the team");
        assertEquals(SlaService.ON_TRACK, ticket.getSlaResolutionStatus());
    }

    @Test
    void marksAtRiskOnceTheWarningThresholdIsCrossed() {
        // First response: 100-minute target with 10 minutes left, so 90% consumed — past the 80%
        // threshold. Resolution: 10,000-minute target with 9,000 left, so only 10% consumed.
        Ticket ticket = ticketWithDeadlines(Instant.now().plusSeconds(600), Instant.now().plusSeconds(540_000));
        ticket.setSlaPolicy(policy(100, 10_000));

        slaService.checkTicketSla(ticket);

        assertEquals(SlaService.AT_RISK, ticket.getSlaFirstResponseStatus());
        assertEquals(SlaService.ON_TRACK, ticket.getSlaResolutionStatus());
    }

    @Test
    void marksBreachedOnceTheDeadlinePasses() {
        Ticket ticket = ticketWithDeadlines(Instant.now().minusSeconds(60), Instant.now().plusSeconds(86_400));
        ticket.setSlaPolicy(policy(60, 10_000));

        slaService.checkTicketSla(ticket);

        assertEquals(SlaService.BREACHED, ticket.getSlaFirstResponseStatus());
    }

    @Test
    void freezesTheOutcomeOnceTheObligationIsDischarged() {
        Ticket met = ticketWithDeadlines(Instant.now().plusSeconds(600), Instant.now().plusSeconds(86_400));
        met.setSlaPolicy(policy(60, 10_000));
        met.setFirstResponseAt(Instant.now().minusSeconds(120));
        slaService.checkTicketSla(met);
        assertEquals(SlaService.MET, met.getSlaFirstResponseStatus());

        Ticket late = ticketWithDeadlines(Instant.now().minusSeconds(600), Instant.now().plusSeconds(86_400));
        late.setSlaPolicy(policy(60, 10_000));
        late.setFirstResponseAt(Instant.now().minusSeconds(60));
        slaService.checkTicketSla(late);
        assertEquals(SlaService.BREACHED, late.getSlaFirstResponseStatus(),
                "answering after the deadline is still a breach");
    }

    @Test
    void escalatesOnlyAfterTheEscalationGracePeriod() {
        SlaPolicy withGrace = policy(60, 480);
        withGrace.setEscalationMinutes(30);

        // Breached 10 minutes ago: inside the 30-minute grace, so no escalation yet.
        Ticket fresh = ticketWithDeadlines(Instant.now().minusSeconds(600), Instant.now().plusSeconds(86_400));
        fresh.setSlaPolicy(withGrace);
        slaService.checkTicketSla(fresh);
        assertEquals(SlaService.BREACHED, fresh.getSlaFirstResponseStatus());
        assertNull(fresh.getEscalatedAt(), "grace period not yet elapsed");

        // Breached 45 minutes ago: past the grace period, so it escalates.
        Ticket stale = ticketWithDeadlines(Instant.now().minusSeconds(2700), Instant.now().plusSeconds(86_400));
        stale.setSlaPolicy(withGrace);
        slaService.checkTicketSla(stale);
        assertNotNull(stale.getEscalatedAt());
        assertEquals(1, stale.getEscalationLevel());
        assertEquals(TicketStatus.ESCALATED, stale.getStatus());
    }

    @Test
    void waitingOnTheCustomerStopsTheClockDuringASweep() {
        Ticket ticket = ticketWithDeadlines(Instant.now().minusSeconds(3600), Instant.now().minusSeconds(600));
        ticket.setSlaPolicy(policy(60, 480));
        ticket.setStatus(TicketStatus.WAITING_FOR_CUSTOMER);

        slaService.checkTicketSla(ticket);

        assertEquals(SlaService.PAUSED, ticket.getSlaFirstResponseStatus(),
                "a paused ticket must not be judged breached by the sweep");
        assertEquals(SlaService.PAUSED, ticket.getSlaResolutionStatus());
    }

    @Test
    void businessHoursPolicyDefersDeadlinesPastTheWeekend() {
        BusinessCalendar calendar = new BusinessCalendar();
        calendar.setTimezone("UTC");
        calendar.setWorkStartMinute(9 * 60);
        calendar.setWorkEndMinute(17 * 60);
        calendar.setWorkDays("1,2,3,4,5");
        calendar.setHolidays(java.util.Set.<LocalDate>of());

        SlaPolicy businessHours = policy(60, 480);
        businessHours.setBusinessHoursOnly(true);
        businessHours.setBusinessCalendar(calendar);

        Ticket ticket = new Ticket();
        ticket.setId(UUID.randomUUID());
        ticket.setPriority(TicketPriority.LOW);
        ticket.setStatus(TicketStatus.TRIAGED);

        // Raised Friday at 16:30 UTC: 30 minutes of Friday remain, so the 60-minute first-response
        // target lands at Monday 09:30 rather than Friday 17:30.
        slaService.applyDeadlinesFrom(ticket, businessHours, Instant.parse("2026-03-06T16:30:00Z"));

        assertEquals(Instant.parse("2026-03-09T09:30:00Z"), ticket.getFirstResponseDeadline());
    }

    @Test
    void continuousPolicyIgnoresWorkingHours() {
        Ticket ticket = new Ticket();
        ticket.setId(UUID.randomUUID());
        ticket.setPriority(TicketPriority.URGENT);
        ticket.setStatus(TicketStatus.TRIAGED);

        slaService.applyDeadlinesFrom(ticket, policy(60, 480), Instant.parse("2026-03-06T16:30:00Z"));

        assertEquals(Instant.parse("2026-03-06T17:30:00Z"), ticket.getFirstResponseDeadline());
        assertEquals(Instant.parse("2026-03-07T00:30:00Z"), ticket.getResolutionDeadline());
    }
}
