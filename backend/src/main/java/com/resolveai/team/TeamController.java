package com.resolveai.team;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @GetMapping("/teams")
    @PreAuthorize("hasAnyRole('SUPPORT_ENGINEER','SUPPORT_MANAGER','ADMINISTRATOR')")
    public List<TeamService.TeamDto> listTeams() {
        return teamService.listTeams();
    }

    @PostMapping("/teams")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public TeamService.TeamDto create(@RequestBody TeamService.CreateTeamRequest request) {
        return teamService.createTeam(request);
    }

    @GetMapping("/teams/{id}/members")
    @PreAuthorize("hasAnyRole('SUPPORT_ENGINEER','SUPPORT_MANAGER','ADMINISTRATOR')")
    public List<TeamService.MemberDto> members(@PathVariable UUID id) {
        return teamService.getMembers(id);
    }

    @PostMapping("/teams/{id}/members")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public TeamService.MemberDto addMember(@PathVariable UUID id, @RequestBody AddMemberRequest request) {
        return teamService.addMember(id, request.userId(), request.lead());
    }

    @DeleteMapping("/teams/{id}/members/{userId}")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public void removeMember(@PathVariable UUID id, @PathVariable UUID userId) {
        teamService.removeMember(id, userId);
    }

    @GetMapping("/skills")
    @PreAuthorize("hasAnyRole('SUPPORT_ENGINEER','SUPPORT_MANAGER','ADMINISTRATOR')")
    public List<TeamService.SkillDto> skills() {
        return teamService.listSkills();
    }

    public record AddMemberRequest(UUID userId, boolean lead) {}
}
