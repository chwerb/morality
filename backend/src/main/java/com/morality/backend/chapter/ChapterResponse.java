package com.morality.backend.chapter;

import java.util.UUID;

public record ChapterResponse(UUID id, UUID experienceId, String title, String description, int position) {

    static ChapterResponse from(Chapter chapter) {
        return new ChapterResponse(chapter.getId(), chapter.getExperience().getId(), chapter.getTitle(),
                chapter.getDescription(), chapter.getPosition());
    }
}
