package com.resolveai.ticket;

import com.resolveai.common.BusinessException;
import org.springframework.http.HttpStatus;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public final class TicketStateMachine {

    private static final Map<TicketStatus, Set<TicketStatus>> TRANSITIONS = Map.ofEntries(
            Map.entry(TicketStatus.NEW, EnumSet.of(TicketStatus.TRIAGED, TicketStatus.DUPLICATE, TicketStatus.ESCALATED)),
            Map.entry(TicketStatus.TRIAGED, EnumSet.of(TicketStatus.ASSIGNED, TicketStatus.DUPLICATE, TicketStatus.ESCALATED)),
            Map.entry(TicketStatus.ASSIGNED, EnumSet.of(TicketStatus.IN_PROGRESS, TicketStatus.DUPLICATE, TicketStatus.ESCALATED)),
            Map.entry(TicketStatus.IN_PROGRESS, EnumSet.of(
                    TicketStatus.WAITING_FOR_CUSTOMER, TicketStatus.WAITING_FOR_INTERNAL_TEAM,
                    TicketStatus.RESOLVED, TicketStatus.ESCALATED)),
            Map.entry(TicketStatus.WAITING_FOR_CUSTOMER, EnumSet.of(
                    TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED, TicketStatus.ESCALATED)),
            Map.entry(TicketStatus.WAITING_FOR_INTERNAL_TEAM, EnumSet.of(
                    TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED, TicketStatus.ESCALATED)),
            Map.entry(TicketStatus.RESOLVED, EnumSet.of(TicketStatus.CLOSED, TicketStatus.IN_PROGRESS)),
            Map.entry(TicketStatus.CLOSED, EnumSet.of(TicketStatus.IN_PROGRESS)),
            Map.entry(TicketStatus.ESCALATED, EnumSet.of(TicketStatus.IN_PROGRESS)),
            Map.entry(TicketStatus.DUPLICATE, EnumSet.noneOf(TicketStatus.class))
    );

    private TicketStateMachine() {
    }

    public static void validateTransition(TicketStatus from, TicketStatus to) {
        Set<TicketStatus> allowed = TRANSITIONS.getOrDefault(from, Set.of());
        if (!allowed.contains(to)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_TRANSITION",
                    "Cannot transition from " + from + " to " + to);
        }
    }

    public static boolean canTransition(TicketStatus from, TicketStatus to) {
        return TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }
}
