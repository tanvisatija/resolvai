package com.resolveai.ticket;

import com.resolveai.assignment.AssignmentEngine;
import com.resolveai.auth.UserPrincipal;
import com.resolveai.common.BusinessException;
import com.resolveai.common.Role;
import com.resolveai.common.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

/**
 * Applies one operation across many tickets, reporting each ticket's outcome.
 *
 * <p>Deliberately <strong>not</strong> {@code @Transactional}. Every per-ticket call below crosses a
 * proxy boundary into a transactional method, so each ticket commits or rolls back on its own. Were
 * this method to hold one shared transaction, a single failing ticket would mark it rollback-only
 * and take every already-succeeded ticket down with it at commit time — the opposite of the partial
 * success a queue triage screen needs.
 */
@Service
public class TicketBulkService {

    private static final int MAX_BULK_TICKETS = 100;

    private final TicketService ticketService;
    private final AssignmentEngine assignmentEngine;

    public TicketBulkService(TicketService ticketService, AssignmentEngine assignmentEngine) {
        this.ticketService = ticketService;
        this.assignmentEngine = assignmentEngine;
    }

    public TicketService.BulkResult bulkUpdate(TicketService.BulkRequest request) {
        UserPrincipal user = SecurityUtils.currentUser();
        if (user.role() == Role.CUSTOMER) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Customers cannot bulk edit");
        }
        if (request.ticketIds() == null || request.ticketIds().isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "NO_TICKETS", "No ticket ids supplied");
        }
        if (request.ticketIds().size() > MAX_BULK_TICKETS) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "BULK_TOO_LARGE",
                    "At most " + MAX_BULK_TICKETS + " tickets per bulk operation");
        }
        String operation = request.operation() == null ? "" : request.operation().toUpperCase();
        assertOperationInputs(operation, request);

        List<TicketService.BulkOutcome> outcomes = new ArrayList<>();
        for (UUID ticketId : new LinkedHashSet<>(request.ticketIds())) {
            try {
                apply(operation, ticketId, request, user.id());
                outcomes.add(new TicketService.BulkOutcome(ticketId, true, null));
            } catch (BusinessException e) {
                // A per-ticket failure is data, not an error: report it and carry on.
                outcomes.add(new TicketService.BulkOutcome(ticketId, false, e.getMessage()));
            }
        }

        long succeeded = outcomes.stream().filter(TicketService.BulkOutcome::success).count();
        ticketService.recordBulkAudit(operation, request.ticketIds(), succeeded);

        return new TicketService.BulkResult(outcomes.size(), succeeded,
                outcomes.size() - succeeded, outcomes);
    }

    private void apply(String operation, UUID ticketId,
                       TicketService.BulkRequest request, UUID actorId) {
        switch (operation) {
            case "ASSIGN" -> assignmentEngine.manualAssign(ticketId, request.engineerId(), actorId);
            case "TRANSITION" -> ticketService.transition(ticketId,
                    new TicketService.TransitionRequest(request.targetStatus(), null, request.reason()));
            case "PRIORITY" -> ticketService.update(ticketId, new TicketService.UpdateTicketRequest(
                    request.priority(), null, null, null, null, null, null));
            case "TEAM" -> ticketService.update(ticketId, new TicketService.UpdateTicketRequest(
                    null, null, null, null, null, null, request.teamId()));
            case "TAG" -> ticketService.addTags(ticketId, request.tags());
            default -> throw new IllegalStateException("Unvalidated operation: " + operation);
        }
    }

    /** Rejects a malformed request once, up front, rather than once per ticket. */
    private void assertOperationInputs(String operation, TicketService.BulkRequest request) {
        switch (operation) {
            case "ASSIGN" -> require(request.engineerId() != null, "ENGINEER_REQUIRED",
                    "Bulk assign needs an engineerId");
            case "TEAM" -> require(request.teamId() != null, "TEAM_REQUIRED",
                    "Bulk team change needs a teamId");
            case "PRIORITY" -> require(request.priority() != null && !request.priority().isBlank(),
                    "PRIORITY_REQUIRED", "Bulk priority change needs a priority");
            case "TRANSITION" -> require(
                    request.targetStatus() != null && !request.targetStatus().isBlank(),
                    "STATUS_REQUIRED", "Bulk transition needs a targetStatus");
            case "TAG" -> require(request.tags() != null && !request.tags().isEmpty(),
                    "TAGS_REQUIRED", "Bulk tag needs tags");
            default -> throw new BusinessException(HttpStatus.BAD_REQUEST, "UNKNOWN_OPERATION",
                    "Unsupported bulk operation: " + request.operation());
        }
    }

    private void require(boolean condition, String code, String message) {
        if (!condition) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, code, message);
        }
    }
}
