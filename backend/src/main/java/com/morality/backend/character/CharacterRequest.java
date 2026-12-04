package com.morality.backend.character;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CharacterRequest(
        @NotBlank @Size(min = 1, max = 120)
        @Schema(example = "Mira") String name,
        @Size(max = 10000)
        @Schema(example = "The ferryman's apprentice.") String description
) {
}
