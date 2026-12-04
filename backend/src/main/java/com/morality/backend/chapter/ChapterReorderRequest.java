package com.morality.backend.chapter;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

@Schema(description = "The complete chapter ID list in its desired order; an empty list is valid only for an empty experience.")
public record ChapterReorderRequest(
        @NotNull
        @Schema(description = "Every chapter of this experience exactly once. Duplicates, missing IDs and IDs belonging to another experience are rejected.")
        List<@NotNull UUID> chapterIds
) {
}
