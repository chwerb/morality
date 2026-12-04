package com.morality.backend.experience;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Size;

@Schema(description = "Writer metadata. Null/omitted added fields preserve values on update; ownership and lifecycle cannot be reassigned.")
public record ExperienceRequest(
        @NotBlank @Size(min = 1, max = 160)
        @Schema(example = "The last crossing") String title,
        @Size(max = 10000)
        @Schema(example = "A story about loyalty and responsibility.") String description,
        @Size(min = 10, max = 280)
        @Schema(description = "Short introduction, trimmed before validation; optional for legacy drafts.", example = "One crossing forces a choice between loyalty and duty.") String summary,
        @Size(min = 3, max = 80)
        @Schema(description = "Free-text philosophical theme, not a public catalogue enum.", example = "Justice & loyalty") String theme,
        @Min(1) @Max(240)
        @Schema(description = "Estimated whole minutes; unknown legacy values are null.", example = "20") Integer estimatedMinutes,
        @Schema(description = "Optional compatibility assertion, not a lifecycle command. PUBLISHED is rejected with 409; DRAFT never demotes a published record.", example = "DRAFT") ExperienceStatus status
) {
    public ExperienceRequest {
        if (summary != null) summary = summary.strip();
        if (theme != null) theme = theme.strip();
    }

    public ExperienceRequest(String title, String description) {
        this(title, description, null, null, null, null);
    }
}
