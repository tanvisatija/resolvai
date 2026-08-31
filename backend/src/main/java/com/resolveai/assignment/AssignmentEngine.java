package com.resolveai.assignment;

import com.resolveai.common.BusinessException;
import com.resolveai.team.EngineerSkill;
import com.resolveai.team.EngineerSkillRepository;
import com.resolveai.team.Team;
import com.resolveai.team.TeamMember;
import com.resolveai.team.TeamMemberRepository;
import com.resolveai.ticket.Ticket;
import com.resolveai.ticket.TicketAssignment;
import com.resolveai.ticket.TicketAssignmentRepository;
import com.resolveai.ticket.TicketRepository;
import com.resolveai.ticket.TicketStateMachine;
import com.resolveai.ticket.TicketStatus;
import com.resolveai.user.User;
import com.resolveai.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AssignmentEngine {

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final EngineerSkillRepository engineerSkillRepository;
    private final TicketAssignmentRepository assignmentRepository;

    public AssignmentEngine(TicketRepository ticketRepository,
                              UserRepository userRepository,
                              TeamMemberRepository teamMemberRepository,
                              EngineerSkillRepository engineerSkillRepository,
                              TicketAssignmentRepository assignmentRepository) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.engineerSkillRepository = engineerSkillRepository;
        this.assignmentRepository = assignmentRepository;
    }

    @Transactional
    public AssignmentResult autoAssign(Ticket ticket, Team team) {
        ticket = ticketRepository.findByIdForUpdate(ticket.getId()).orElseThrow();
        List<User> candidates = teamMemberRepository.findByTeamId(team.getId()).stream()
                .map(TeamMember::getUser)
                .filter(User::isActive)
                .filter(u -> "AVAILABLE".equals(u.getAvailabilityStatus()))
                .toList();

        Set<UUID> requiredSkillIds = ticket.getRequiredSkills().stream()
                .map(s -> s.getId())
                .collect(Collectors.toSet());

        User best = null;
        String explanation = "No available engineer with capacity";
        int bestScore = -1;

        for (User engineer : candidates) {
            User locked = userRepository.findByIdForUpdate(engineer.getId()).orElseThrow();
            long active = userRepository.countActiveTickets(locked.getId());
            if (active >= locked.getMaxConcurrentTickets()) {
                continue;
            }
            int score = scoreEngineer(locked, requiredSkillIds, active);
            if (score > bestScore) {
                bestScore = score;
                best = locked;
                explanation = "Selected engineer with score " + score + ", active tickets: " + active;
            }
        }

        if (best == null) {
            ticket.setAssignedTeam(team);
            ticketRepository.save(ticket);
            return new AssignmentResult(null, explanation, false);
        }

        return assignEngineer(ticket, best, null, "AUTO", explanation);
    }

    @Transactional
    public AssignmentResult acceptAssignment(UUID ticketId, UUID engineerId) {
        Ticket ticket = ticketRepository.findByIdForUpdate(ticketId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        User engineer = userRepository.findByIdForUpdate(engineerId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Engineer not found"));

        long active = userRepository.countActiveTickets(engineerId);
        if (active >= engineer.getMaxConcurrentTickets()) {
            throw new BusinessException(HttpStatus.CONFLICT, "CAPACITY_EXCEEDED",
                    "Engineer at maximum capacity");
        }

        return assignEngineer(ticket, engineer, engineer, "ACCEPT", "Engineer accepted assignment");
    }

    @Transactional
    public AssignmentResult manualAssign(UUID ticketId, UUID engineerId, UUID assignedBy) {
        Ticket ticket = ticketRepository.findByIdForUpdate(ticketId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found"));
        User engineer = userRepository.findByIdForUpdate(engineerId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Engineer not found"));
        User assigner = userRepository.findById(assignedBy).orElseThrow();

        long active = userRepository.countActiveTickets(engineerId);
        if (active >= engineer.getMaxConcurrentTickets()) {
            throw new BusinessException(HttpStatus.CONFLICT, "CAPACITY_EXCEEDED",
                    "Engineer at maximum capacity");
        }

        return assignEngineer(ticket, engineer, assigner, "MANUAL", "Manual assignment by manager");
    }

    private AssignmentResult assignEngineer(Ticket ticket, User engineer, User assignedBy,
                                              String type, String explanation) {
        if (ticket.getStatus() == TicketStatus.TRIAGED || ticket.getStatus() == TicketStatus.NEW) {
            TicketStateMachine.validateTransition(ticket.getStatus(), TicketStatus.ASSIGNED);
            ticket.setStatus(TicketStatus.ASSIGNED);
        }
        ticket.setAssignedEngineer(engineer);
        ticket.setAssignmentExplanation(explanation);
        ticketRepository.save(ticket);

        TicketAssignment assignment = new TicketAssignment();
        assignment.setTicket(ticket);
        assignment.setEngineer(engineer);
        assignment.setAssignedBy(assignedBy);
        assignment.setAssignmentType(type);
        assignment.setExplanation(explanation);
        assignmentRepository.save(assignment);

        return new AssignmentResult(engineer.getId(), explanation, true);
    }

    private int scoreEngineer(User engineer, Set<UUID> requiredSkills, long activeTickets) {
        List<EngineerSkill> skills = engineerSkillRepository.findByUserId(engineer.getId());
        int skillScore = 0;
        for (EngineerSkill es : skills) {
            if (requiredSkills.contains(es.getSkillId())) {
                skillScore += es.getProficiency();
            }
        }
        return skillScore * 10 - (int) activeTickets;
    }

    public record AssignmentResult(UUID engineerId, String explanation, boolean assigned) {}
}
