package com.resolveai.ticket;

import com.resolveai.auth.UserPrincipal;
import com.resolveai.common.BusinessException;
import com.resolveai.common.Role;
import com.resolveai.team.TeamMemberRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class TicketAccessService {

    private final TeamMemberRepository teamMemberRepository;

    public TicketAccessService(TeamMemberRepository teamMemberRepository) {
        this.teamMemberRepository = teamMemberRepository;
    }

    public void assertCanView(UserPrincipal user, Ticket ticket) {
        if (!canView(user, ticket)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                    "You cannot access this ticket");
        }
    }

    public boolean canView(UserPrincipal user, Ticket ticket) {
        return switch (user.role()) {
            case CUSTOMER -> ticket.getCustomer().getId().equals(user.id());
            case SUPPORT_ENGINEER -> isAssigned(user, ticket) || isUnassignedEligible(ticket);
            case SUPPORT_MANAGER -> ticket.getAssignedTeam() != null
                    && teamMemberRepository.existsByTeamIdAndUserId(ticket.getAssignedTeam().getId(), user.id());
            case ADMINISTRATOR -> true;
        };
    }

    public void assertCanModify(UserPrincipal user, Ticket ticket) {
        if (!canModify(user, ticket)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                    "You cannot modify this ticket");
        }
    }

    public boolean canModify(UserPrincipal user, Ticket ticket) {
        return switch (user.role()) {
            case CUSTOMER -> false;
            case SUPPORT_ENGINEER -> isAssigned(user, ticket);
            case SUPPORT_MANAGER -> ticket.getAssignedTeam() != null
                    && teamMemberRepository.existsByTeamIdAndUserId(ticket.getAssignedTeam().getId(), user.id());
            case ADMINISTRATOR -> true;
        };
    }

    public boolean canAddInternalNote(UserPrincipal user, Ticket ticket) {
        return user.role() != Role.CUSTOMER && canModify(user, ticket);
    }

    private boolean isAssigned(UserPrincipal user, Ticket ticket) {
        return ticket.getAssignedEngineer() != null
                && ticket.getAssignedEngineer().getId().equals(user.id());
    }

    private boolean isUnassignedEligible(Ticket ticket) {
        return ticket.getAssignedEngineer() == null
                && ticket.getStatus() != TicketStatus.CLOSED
                && ticket.getStatus() != TicketStatus.DUPLICATE;
    }
}
