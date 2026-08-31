package com.resolveai.auth;

import com.resolveai.common.Role;

import java.util.UUID;

public record UserPrincipal(
        UUID id,
        String email,
        Role role,
        String firstName,
        String lastName
) {
}
