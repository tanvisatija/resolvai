package com.resolveai.team;

import com.resolveai.common.BusinessException;
import com.resolveai.user.User;
import com.resolveai.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TeamService {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final SkillRepository skillRepository;
    private final UserRepository userRepository;

    public TeamService(TeamRepository teamRepository,
                       TeamMemberRepository teamMemberRepository,
                       SkillRepository skillRepository,
                       UserRepository userRepository) {
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.skillRepository = skillRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<TeamDto> listTeams() {
        return teamRepository.findAll().stream().map(this::toDto).toList();
    }

    @Transactional
    public TeamDto createTeam(CreateTeamRequest request) {
        Team team = new Team();
        team.setName(request.name());
        team.setDescription(request.description());
        return toDto(teamRepository.save(team));
    }

    @Transactional(readOnly = true)
    public List<MemberDto> getMembers(UUID teamId) {
        return teamMemberRepository.findByTeamId(teamId).stream()
                .map(m -> new MemberDto(m.getUserId(), m.getUser().getEmail(),
                        m.getUser().getFirstName() + " " + m.getUser().getLastName(), m.isLead()))
                .toList();
    }

    @Transactional
    public MemberDto addMember(UUID teamId, UUID userId, boolean lead) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Team not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "User not found"));
        TeamMember member = new TeamMember();
        member.setTeamId(team.getId());
        member.setUserId(user.getId());
        member.setLead(lead);
        teamMemberRepository.save(member);
        return new MemberDto(user.getId(), user.getEmail(), user.getFirstName() + " " + user.getLastName(), lead);
    }

    @Transactional
    public void removeMember(UUID teamId, UUID userId) {
        teamMemberRepository.deleteById(new TeamMemberId(teamId, userId));
    }

    @Transactional(readOnly = true)
    public List<SkillDto> listSkills() {
        return skillRepository.findAll().stream()
                .map(s -> new SkillDto(s.getId(), s.getName(), s.getCategory()))
                .toList();
    }

    private TeamDto toDto(Team team) {
        return new TeamDto(team.getId(), team.getName(), team.getDescription(), team.isActive());
    }

    public record TeamDto(UUID id, String name, String description, boolean active) {}
    public record CreateTeamRequest(String name, String description) {}
    public record MemberDto(UUID userId, String email, String name, boolean lead) {}
    public record SkillDto(UUID id, String name, String category) {}
}
