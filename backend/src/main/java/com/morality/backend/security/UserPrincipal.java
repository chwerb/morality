package com.morality.backend.security;

import com.morality.backend.user.Role;

import java.security.Principal;
import java.util.UUID;

public record UserPrincipal(UUID id, String email, Role role) implements Principal {
    @Override
    public String getName() {
        return id.toString();
    }
}
