package com.resolveai.common;

import com.resolveai.auth.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static UserPrincipal currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserPrincipal principal)) {
            throw new BusinessException(org.springframework.http.HttpStatus.UNAUTHORIZED,
                    "UNAUTHORIZED", "Authentication required");
        }
        return principal;
    }

    public static UUID currentUserId() {
        return currentUser().id();
    }

    public static Role currentRole() {
        return currentUser().role();
    }

    public static boolean hasRole(Role role) {
        return currentRole() == role;
    }

    public static boolean isStaff() {
        Role role = currentRole();
        return role == Role.SUPPORT_ENGINEER || role == Role.SUPPORT_MANAGER || role == Role.ADMINISTRATOR;
    }

    public static boolean isManagerOrAdmin() {
        Role role = currentRole();
        return role == Role.SUPPORT_MANAGER || role == Role.ADMINISTRATOR;
    }
}
