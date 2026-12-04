package com.morality.backend.chapter;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record ChapterResponse(UUID id, UUID experienceId, String title, String description, int position,
                              @Schema(description = "Count of actual scenes in this chapter; derived from persisted scene rows.")
                              long sceneCount) {

    public ChapterResponse(UUID id, UUID experienceId, String title, String description, int position) {
        this(id, experienceId, title, description, position, 0);
    }

    static ChapterResponse from(Chapter chapter, long sceneCount) {
        return new ChapterResponse(chapter.getId(), chapter.getExperience().getId(), chapter.getTitle(),
                chapter.getDescription(), chapter.getPosition(), sceneCount);
    }
}
