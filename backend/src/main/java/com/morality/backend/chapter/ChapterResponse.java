package com.morality.backend.chapter;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record ChapterResponse(UUID id, UUID experienceId, String title, String description, int position,
                              @Schema(description = "Unknown (null) until scene persistence exists. Will be derived from actual scenes, never stored as a placeholder.", nullable = true)
                              Long sceneCount) {

    public ChapterResponse(UUID id, UUID experienceId, String title, String description, int position) {
        this(id, experienceId, title, description, position, null);
    }

    static ChapterResponse from(Chapter chapter) {
        return new ChapterResponse(chapter.getId(), chapter.getExperience().getId(), chapter.getTitle(),
                chapter.getDescription(), chapter.getPosition(), null);
    }
}
