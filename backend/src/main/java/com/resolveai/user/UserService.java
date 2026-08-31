package com.resolveai.user;

import com.resolveai.auth.UserPrincipal;
import com.resolveai.common.BusinessException;
import com.resolveai.common.PageResponse;
import com.resolveai.common.Role;
import com.resolveai.common.SecurityUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserProfile getMe() {
        return toProfile(userRepository.findById(SecurityUtils.currentUserId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "User not found")));
    }

    @Transactional
    public UserProfile updateMe(UpdateProfileRequest request) {
        User user = userRepository.findById(SecurityUtils.currentUserId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "User not found"));
        if (request.firstName() != null) user.setFirstName(request.firstName());
        if (request.lastName() != null) user.setLastName(request.lastName());
        return toProfile(userRepository.save(user));
    }

    /**
     * Lists users, optionally narrowed to one role. Administrators see everyone; managers are
     * limited to support engineers, which is what queue and assignment screens actually need.
     */
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER','ADMINISTRATOR')")
    public PageResponse<UserProfile> listUsers(String role, int page, int size) {
        Role requestedRole = parseRole(role);
        if (SecurityUtils.currentRole() == Role.SUPPORT_MANAGER) {
            if (requestedRole != null && requestedRole != Role.SUPPORT_ENGINEER) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                        "Managers may only list support engineers");
            }
            requestedRole = Role.SUPPORT_ENGINEER;
        }
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(size, 100), Sort.by("email"));
        var result = requestedRole != null
                ? userRepository.findByRole(requestedRole, pageable)
                : userRepository.findAll(pageable);
        return PageResponse.from(result.map(this::toProfile));
    }

    private Role parseRole(String role) {
        if (role == null || role.isBlank()) {
            return null;
        }
        try {
            return Role.valueOf(role.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_ROLE", "Unknown role: " + role);
        }
    }

    @Transactional(readOnly = true)
    public WorkloadSummary getWorkload(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "NOT_FOUND", "User not found"));
        long active = userRepository.countActiveTickets(userId);
        return new WorkloadSummary(userId, user.getEmail(), active, user.getMaxConcurrentTickets());
    }

    private UserProfile toProfile(User user) {
        return new UserProfile(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(),
                user.getRole(), user.isActive(), user.getAvailabilityStatus(),
                user.getMaxConcurrentTickets(),
                user.getOrganization() != null ? user.getOrganization().getName() : null);
    }

    public record UserProfile(UUID id, String email, String firstName, String lastName, Role role,
                              boolean active, String availabilityStatus, int maxConcurrentTickets,
                              String organizationName) {}

    public record UpdateProfileRequest(String firstName, String lastName) {}

    public record WorkloadSummary(UUID userId, String email, long activeTickets, int maxCapacity) {}
}
