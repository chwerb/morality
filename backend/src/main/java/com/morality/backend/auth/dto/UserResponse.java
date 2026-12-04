package com.morality.backend.auth.dto;

import com.morality.backend.user.Role;
import com.morality.backend.user.User;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

@Schema(description = "Public account information; never includes password or password hash")
public record UserResponse(UUID id, String email, String displayName, Role role) {
    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole());
    }
}
