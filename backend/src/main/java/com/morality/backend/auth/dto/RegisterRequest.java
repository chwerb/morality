package com.morality.backend.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Locale;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 254)
        @Schema(example = "writer@example.com") String email,
        @NotBlank @Size(max = 80)
        @Schema(example = "Alex") String displayName,
        @NotBlank @Size(min = 8, max = 128)
        @Schema(format = "password", accessMode = Schema.AccessMode.WRITE_ONLY,
                minLength = 8, maxLength = 128) String password) {

    public RegisterRequest {
        email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
        displayName = displayName == null ? null : displayName.strip();
    }

    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", displayName=" + displayName + ", password=[REDACTED]]";
    }
}
