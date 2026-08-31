package com.resolveai.sla;

import com.resolveai.auth.UserPrincipal;
import com.resolveai.common.BusinessException;
import com.resolveai.common.SecurityUtils;
import com.resolveai.ticket.Ticket;
import com.resolveai.ticket.TicketAccessService;
import com.resolveai.ticket.TicketRepository;
import com.resolveai.ticket.TicketSlaEvent;
import com.resolveai.ticket.TicketSlaEventRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class SlaController {

    private final SlaPolicyRepository policyRepository;
    private final BusinessCalendarRepository calendarRepository;
    private final TicketRepository ticketRepository;
    private final TicketSlaEventRepository slaEventRepository;
    private final TicketAccessService accessService;

    public SlaController(SlaPolicyRepository policyRepository,
                         BusinessCalendarRepository calendarRepository,
                         TicketRepository ticketRepository,
                         TicketSlaEventRepository slaEventRepository,
                         TicketAccessService accessService) {
        this.policyRepository = policyRepository;
        this.calendarRepository = calendarRepository;
        this.ticketRepository = ticketRepository;
        this.slaEventRepository = slaEventRepository;
        this.accessService = accessService;
    }

    @GetMapping("/tickets/{id}/sla")
    public SlaStatusResponse ticketSla(@PathVariable UUID id) {
        UserPrincipal user = SecurityUtils.currentUser();
        Ticket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        accessService.assertCanView(user, ticket);
        List<SlaEventDto> events = slaEventRepository.findByTicketIdOrderByOccurredAtAsc(id).stream()
                .map(SlaEventDto::from)
                .toList();
        SlaPolicy policy = ticket.getSlaPolicy();
        return new SlaStatusResponse(
                ticket.getSlaFirstResponseStatus(),
                ticket.getSlaResolutionStatus(),
                ticket.getFirstResponseDeadline(),
                ticket.getResolutionDeadline(),
                ticket.getSlaPausedAt(),
                ticket.getSlaPausedMillis(),
                ticket.getEscalatedAt(),
                ticket.getEscalationLevel(),
                policy != null ? policy.getName() : null,
                policy != null && policy.isBusinessHoursOnly(),
                policy != null && policy.getBusinessCalendar() != null
                        ? policy.getBusinessCalendar().getName() : null,
                events
        );
    }

    // ---------------------------------------------------------------- policies

    @GetMapping("/sla/policies")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public List<SlaPolicyDto> policies() {
        return policyRepository.findByActiveTrue().stream().map(SlaPolicyDto::from).toList();
    }

    @PostMapping("/sla/policies")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public SlaPolicyDto createPolicy(@Valid @RequestBody SlaPolicyRequest request) {
        return SlaPolicyDto.from(policyRepository.save(apply(new SlaPolicy(), request)));
    }

    @PutMapping("/sla/policies/{id}")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public SlaPolicyDto updatePolicy(@PathVariable UUID id, @Valid @RequestBody SlaPolicyRequest request) {
        SlaPolicy policy = policyRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Policy not found"));
        return SlaPolicyDto.from(policyRepository.save(apply(policy, request)));
    }

    /** Deactivates rather than deletes: tickets keep a foreign key to the policy that judged them. */
    @DeleteMapping("/sla/policies/{id}")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public SlaPolicyDto deactivatePolicy(@PathVariable UUID id) {
        SlaPolicy policy = policyRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Policy not found"));
        policy.setActive(false);
        return SlaPolicyDto.from(policyRepository.save(policy));
    }

    private SlaPolicy apply(SlaPolicy policy, SlaPolicyRequest request) {
        policy.setName(request.name());
        policy.setPriority(blankToNull(request.priority()));
        policy.setCategory(blankToNull(request.category()));
        policy.setCustomerTier(blankToNull(request.customerTier()));
        policy.setFirstResponseMinutes(request.firstResponseMinutes());
        policy.setResolutionMinutes(request.resolutionMinutes());
        policy.setWarningThresholdPercent(request.warningThresholdPercent());
        policy.setEscalationMinutes(request.escalationMinutes());
        policy.setBusinessHoursOnly(request.businessHoursOnly());
        policy.setActive(request.active());
        if (request.businessHoursOnly()) {
            if (request.businessCalendarId() == null) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "CALENDAR_REQUIRED",
                        "A business-hours policy needs a business calendar");
            }
            policy.setBusinessCalendar(calendarRepository.findById(request.businessCalendarId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND",
                            "Business calendar not found")));
        } else {
            policy.setBusinessCalendar(null);
        }
        return policy;
    }

    // ---------------------------------------------------------------- business calendars

    @GetMapping("/sla/calendars")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public List<BusinessCalendarDto> calendars() {
        return calendarRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(BusinessCalendarDto::from)
                .toList();
    }

    @PostMapping("/sla/calendars")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public BusinessCalendarDto createCalendar(@Valid @RequestBody BusinessCalendarRequest request) {
        return BusinessCalendarDto.from(calendarRepository.save(apply(new BusinessCalendar(), request)));
    }

    @PutMapping("/sla/calendars/{id}")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public BusinessCalendarDto updateCalendar(@PathVariable UUID id,
                                              @Valid @RequestBody BusinessCalendarRequest request) {
        BusinessCalendar calendar = calendarRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Calendar not found"));
        return BusinessCalendarDto.from(calendarRepository.save(apply(calendar, request)));
    }

    private BusinessCalendar apply(BusinessCalendar calendar, BusinessCalendarRequest request) {
        if (request.workEndMinute() <= request.workStartMinute()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_WINDOW",
                    "Working day must end after it starts");
        }
        try {
            ZoneId.of(request.timezone());
        } catch (RuntimeException e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_TIMEZONE",
                    "Unknown timezone: " + request.timezone());
        }
        calendar.setName(request.name());
        calendar.setTimezone(request.timezone());
        calendar.setWorkStartMinute(request.workStartMinute());
        calendar.setWorkEndMinute(request.workEndMinute());
        calendar.setWorkDays(request.workDays());
        calendar.setActive(request.active());
        calendar.setHolidays(request.holidays() != null ? new HashSet<>(request.holidays()) : new HashSet<>());
        try {
            // Fails fast on a bad work-day list rather than at the next ticket creation.
            calendar.toCalculator();
        } catch (RuntimeException e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_CALENDAR", e.getMessage());
        }
        return calendar;
    }

    // ---------------------------------------------------------------- SLA queues

    @GetMapping("/sla/at-risk")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public List<SlaQueueEntry> atRisk() {
        return ticketRepository.findOpenBySlaStatus(SlaService.AT_RISK).stream()
                .map(SlaQueueEntry::from)
                .toList();
    }

    @GetMapping("/sla/breached")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public List<SlaQueueEntry> breached() {
        return ticketRepository.findOpenBySlaStatus(SlaService.BREACHED).stream()
                .map(SlaQueueEntry::from)
                .toList();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    // ---------------------------------------------------------------- DTOs

    public record SlaStatusResponse(String firstResponseStatus, String resolutionStatus,
                                    Instant firstResponseDeadline, Instant resolutionDeadline,
                                    Instant pausedAt, long pausedMillis,
                                    Instant escalatedAt, int escalationLevel,
                                    String policyName, boolean businessHoursOnly, String calendarName,
                                    List<SlaEventDto> events) {}

    public record SlaEventDto(String eventType, String slaType, Instant occurredAt) {
        static SlaEventDto from(TicketSlaEvent e) {
            return new SlaEventDto(e.getEventType(), e.getSlaType(), e.getOccurredAt());
        }
    }

    public record SlaPolicyRequest(
            @NotBlank String name,
            String priority,
            String category,
            String customerTier,
            @Min(1) @Max(100_000) int firstResponseMinutes,
            @Min(1) @Max(1_000_000) int resolutionMinutes,
            @Min(1) @Max(100) int warningThresholdPercent,
            @Min(0) @Max(100_000) int escalationMinutes,
            boolean businessHoursOnly,
            UUID businessCalendarId,
            boolean active) {}

    public record SlaPolicyDto(UUID id, String name, String priority, String category, String customerTier,
                               int firstResponseMinutes, int resolutionMinutes,
                               int warningThresholdPercent, int escalationMinutes,
                               boolean businessHoursOnly, UUID businessCalendarId, String businessCalendarName,
                               boolean active) {
        static SlaPolicyDto from(SlaPolicy p) {
            BusinessCalendar calendar = p.getBusinessCalendar();
            return new SlaPolicyDto(p.getId(), p.getName(), p.getPriority(), p.getCategory(),
                    p.getCustomerTier(), p.getFirstResponseMinutes(), p.getResolutionMinutes(),
                    p.getWarningThresholdPercent(), p.getEscalationMinutes(), p.isBusinessHoursOnly(),
                    calendar != null ? calendar.getId() : null,
                    calendar != null ? calendar.getName() : null,
                    p.isActive());
        }
    }

    public record BusinessCalendarRequest(
            @NotBlank String name,
            @NotBlank String timezone,
            @Min(0) @Max(1440) int workStartMinute,
            @Min(0) @Max(1440) int workEndMinute,
            @NotBlank String workDays,
            List<LocalDate> holidays,
            boolean active) {}

    public record BusinessCalendarDto(UUID id, String name, String timezone,
                                      int workStartMinute, int workEndMinute, String workDays,
                                      Set<LocalDate> holidays, boolean active) {
        static BusinessCalendarDto from(BusinessCalendar c) {
            return new BusinessCalendarDto(c.getId(), c.getName(), c.getTimezone(),
                    c.getWorkStartMinute(), c.getWorkEndMinute(), c.getWorkDays(),
                    c.getHolidays(), c.isActive());
        }
    }

    /** Flat projection for manager SLA queues; avoids serializing lazy entity graphs. */
    public record SlaQueueEntry(UUID id, String ticketKey, String title, String status, String priority,
                                String firstResponseStatus, String resolutionStatus,
                                Instant firstResponseDeadline, Instant resolutionDeadline,
                                UUID assignedEngineerId, String assignedEngineerName,
                                String teamName, Instant createdAt) {
        static SlaQueueEntry from(Ticket t) {
            return new SlaQueueEntry(t.getId(), t.getTicketKey(), t.getTitle(), t.getStatus().name(),
                    t.getPriority().name(), t.getSlaFirstResponseStatus(), t.getSlaResolutionStatus(),
                    t.getFirstResponseDeadline(), t.getResolutionDeadline(),
                    t.getAssignedEngineer() != null ? t.getAssignedEngineer().getId() : null,
                    t.getAssignedEngineer() != null
                            ? t.getAssignedEngineer().getFirstName() + " " + t.getAssignedEngineer().getLastName()
                            : null,
                    t.getAssignedTeam() != null ? t.getAssignedTeam().getName() : null,
                    t.getCreatedAt());
        }
    }
}
