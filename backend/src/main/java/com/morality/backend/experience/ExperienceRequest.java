package com.morality.backend.experience;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Experience metadata. Ownership is assigned from the authenticated user.")
public record ExperienceRequest(
        @NotBlank @Size(min = 1, max = 160)
        @Schema(example = "The last crossing") String title,
        @Size(max = 10000)
        @Schema(example = "A story about loyalty and responsibility.") String description
) {
}
