package com.resolveai.user;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.resolveai.common.PageResponse;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public UserService.UserProfile me() {
        return userService.getMe();
    }

    @PatchMapping("/me")
    public UserService.UserProfile updateMe(@RequestBody UserService.UpdateProfileRequest request) {
        return userService.updateMe(request);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public PageResponse<UserService.UserProfile> list(
            @RequestParam(required = false) String role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return userService.listUsers(role, page, size);
    }

    @GetMapping("/{id}/workload")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public UserService.WorkloadSummary workload(@PathVariable UUID id) {
        return userService.getWorkload(id);
    }
}
