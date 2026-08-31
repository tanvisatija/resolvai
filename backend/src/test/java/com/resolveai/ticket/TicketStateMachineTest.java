package com.resolveai.ticket;

import com.resolveai.common.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TicketStateMachineTest {

    @Test
    void allowsValidTransitions() {
        assertDoesNotThrow(() -> TicketStateMachine.validateTransition(TicketStatus.NEW, TicketStatus.TRIAGED));
        assertDoesNotThrow(() -> TicketStateMachine.validateTransition(TicketStatus.TRIAGED, TicketStatus.ASSIGNED));
        assertDoesNotThrow(() -> TicketStateMachine.validateTransition(TicketStatus.ASSIGNED, TicketStatus.IN_PROGRESS));
        assertDoesNotThrow(() -> TicketStateMachine.validateTransition(TicketStatus.IN_PROGRESS, TicketStatus.WAITING_FOR_CUSTOMER));
        assertDoesNotThrow(() -> TicketStateMachine.validateTransition(TicketStatus.WAITING_FOR_CUSTOMER, TicketStatus.IN_PROGRESS));
        assertDoesNotThrow(() -> TicketStateMachine.validateTransition(TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED));
        assertDoesNotThrow(() -> TicketStateMachine.validateTransition(TicketStatus.RESOLVED, TicketStatus.CLOSED));
        assertDoesNotThrow(() -> TicketStateMachine.validateTransition(TicketStatus.CLOSED, TicketStatus.IN_PROGRESS));
        assertDoesNotThrow(() -> TicketStateMachine.validateTransition(TicketStatus.IN_PROGRESS, TicketStatus.ESCALATED));
        assertDoesNotThrow(() -> TicketStateMachine.validateTransition(TicketStatus.ESCALATED, TicketStatus.IN_PROGRESS));
    }

    @Test
    void rejectsIllegalTransitions() {
        assertThrows(BusinessException.class,
                () -> TicketStateMachine.validateTransition(TicketStatus.CLOSED, TicketStatus.NEW));
        assertThrows(BusinessException.class,
                () -> TicketStateMachine.validateTransition(TicketStatus.DUPLICATE, TicketStatus.NEW));
        assertThrows(BusinessException.class,
                () -> TicketStateMachine.validateTransition(TicketStatus.CLOSED, TicketStatus.TRIAGED));
    }
}
