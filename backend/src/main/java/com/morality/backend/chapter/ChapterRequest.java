package com.morality.backend.chapter;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ChapterRequest(
        @NotBlank @Size(min = 1, max = 160)
        @Schema(example = "The arrival") String title,
        @Size(max = 10000) String description,
        @NotNull @Positive
        @Schema(description = "Positive display order, unique within the experience. Gaps are allowed.", example = "1")
        Integer position
) {
}
