package com.resolveai.ticket;

import com.resolveai.assignment.AssignmentEngine;
import com.resolveai.auth.UserPrincipal;
import com.resolveai.common.BusinessException;
import com.resolveai.common.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TicketBulkServiceTest {

    private TicketService ticketService;
    private AssignmentEngine assignmentEngine;
    private TicketBulkService bulkService;

    @BeforeEach
    void setUp() {
        ticketService = mock(TicketService.class);
        assignmentEngine = mock(AssignmentEngine.class);
        bulkService = new TicketBulkService(ticketService, assignmentEngine);
        authenticateAs(Role.SUPPORT_MANAGER);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private static void authenticateAs(Role role) {
        UserPrincipal principal = new UserPrincipal(UUID.randomUUID(), "manager@resolveai.dev", role, "Mira", "Osei");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))));
    }

    private static TicketService.BulkRequest assignRequest(List<UUID> ids, UUID engineerId) {
        return new TicketService.BulkRequest("ASSIGN", ids, engineerId, null, null, null, null, null);
    }

    @Test
    void reportsEachTicketIndependentlySoOneFailureDoesNotSinkTheBatch() {
        UUID ok = UUID.randomUUID();
        UUID atCapacity = UUID.randomUUID();
        UUID engineer = UUID.randomUUID();

        when(assignmentEngine.manualAssign(eq(atCapacity), any(), any()))
                .thenThrow(new BusinessException(HttpStatus.CONFLICT, "CAPACITY_EXCEEDED",
                        "Engineer at maximum capacity"));

        TicketService.BulkResult result =
                bulkService.bulkUpdate(assignRequest(List.of(ok, atCapacity), engineer));

        assertEquals(2, result.requested());
        assertEquals(1, result.succeeded());
        assertEquals(1, result.failed());

        TicketService.BulkOutcome okOutcome = result.outcomes().stream()
                .filter(o -> o.ticketId().equals(ok)).findFirst().orElseThrow();
        TicketService.BulkOutcome failedOutcome = result.outcomes().stream()
                .filter(o -> o.ticketId().equals(atCapacity)).findFirst().orElseThrow();

        assertTrue(okOutcome.success());
        assertFalse(failedOutcome.success());
        assertNotNull(failedOutcome.error());
        assertTrue(failedOutcome.error().contains("maximum capacity"));
    }

    @Test
    void deduplicatesRepeatedTicketIds() {
        UUID ticketId = UUID.randomUUID();
        UUID engineer = UUID.randomUUID();

        TicketService.BulkResult result =
                bulkService.bulkUpdate(assignRequest(List.of(ticketId, ticketId, ticketId), engineer));

        assertEquals(1, result.requested(), "the same ticket must only be acted on once");
        verify(assignmentEngine, times(1)).manualAssign(eq(ticketId), eq(engineer), any());
    }

    @Test
    void rejectsMissingOperationInputsUpFrontRatherThanPerTicket() {
        List<UUID> ids = List.of(UUID.randomUUID(), UUID.randomUUID());

        BusinessException noEngineer = assertThrows(BusinessException.class,
                () -> bulkService.bulkUpdate(assignRequest(ids, null)));
        assertEquals("ENGINEER_REQUIRED", noEngineer.getCode());

        BusinessException noTeam = assertThrows(BusinessException.class, () -> bulkService.bulkUpdate(
                new TicketService.BulkRequest("TEAM", ids, null, null, null, null, null, null)));
        assertEquals("TEAM_REQUIRED", noTeam.getCode());

        BusinessException noStatus = assertThrows(BusinessException.class, () -> bulkService.bulkUpdate(
                new TicketService.BulkRequest("TRANSITION", ids, null, null, null, null, null, null)));
        assertEquals("STATUS_REQUIRED", noStatus.getCode());
    }

    @Test
    void rejectsAnUnknownOperation() {
        BusinessException e = assertThrows(BusinessException.class, () -> bulkService.bulkUpdate(
                new TicketService.BulkRequest("DELETE_EVERYTHING", List.of(UUID.randomUUID()),
                        null, null, null, null, null, null)));
        assertEquals("UNKNOWN_OPERATION", e.getCode());
    }

    @Test
    void rejectsAnEmptyOrOversizedSelection() {
        BusinessException empty = assertThrows(BusinessException.class,
                () -> bulkService.bulkUpdate(assignRequest(List.of(), UUID.randomUUID())));
        assertEquals("NO_TICKETS", empty.getCode());

        List<UUID> tooMany = java.util.stream.Stream.generate(UUID::randomUUID).limit(101).toList();
        BusinessException oversized = assertThrows(BusinessException.class,
                () -> bulkService.bulkUpdate(assignRequest(tooMany, UUID.randomUUID())));
        assertEquals("BULK_TOO_LARGE", oversized.getCode());
    }

    @Test
    void refusesCustomers() {
        authenticateAs(Role.CUSTOMER);
        BusinessException e = assertThrows(BusinessException.class,
                () -> bulkService.bulkUpdate(assignRequest(List.of(UUID.randomUUID()), UUID.randomUUID())));
        assertEquals("ACCESS_DENIED", e.getCode());
    }

    @Test
    void auditsTheRunWithTheNumberThatActuallySucceeded() {
        UUID ok = UUID.randomUUID();
        UUID bad = UUID.randomUUID();
        doThrow(new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_TRANSITION", "no"))
                .when(ticketService).transition(eq(bad), any());

        bulkService.bulkUpdate(new TicketService.BulkRequest(
                "TRANSITION", List.of(ok, bad), null, null, "RESOLVED", null, null, null));

        verify(ticketService).recordBulkAudit(eq("TRANSITION"), eq(List.of(ok, bad)), eq(1L));
    }

    @Test
    void routesEachOperationToTheRightCollaborator() {
        UUID ticketId = UUID.randomUUID();
        UUID teamId = UUID.randomUUID();

        bulkService.bulkUpdate(new TicketService.BulkRequest(
                "PRIORITY", List.of(ticketId), null, null, null, "URGENT", null, null));
        bulkService.bulkUpdate(new TicketService.BulkRequest(
                "TEAM", List.of(ticketId), null, teamId, null, null, null, null));
        bulkService.bulkUpdate(new TicketService.BulkRequest(
                "TAG", List.of(ticketId), null, null, null, null, List.of("escalation"), null));

        verify(ticketService, times(2)).update(eq(ticketId), any());
        verify(ticketService).addTags(eq(ticketId), eq(List.of("escalation")));
    }
}
