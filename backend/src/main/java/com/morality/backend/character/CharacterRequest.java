package com.morality.backend.character;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CharacterRequest(
        @NotBlank @Size(min = 1, max = 120)
        @Schema(example = "Mira") String name,
        @Size(max = 10000)
        @Schema(example = "The ferryman's apprentice.") String description,
        @Schema(description = "Narrative role, not an account role. Omitted/null defaults to SUPPORTING on create and preserves the current role on update.",
                example = "PROTAGONIST") CharacterRole role
) {
    public CharacterRequest(String name, String description) {
        this(name, description, null);
    }
}
