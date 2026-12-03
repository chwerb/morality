package com.morality.backend.experience;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Writer-owned experience metadata; no account credentials or narrative content.")
public record ExperienceResponse(
        UUID id,
        String title,
        String description,
        UUID ownerId,
        Instant createdAt,
        Instant updatedAt
) {
    static ExperienceResponse from(Experience experience) {
        return new ExperienceResponse(experience.getId(), experience.getTitle(), experience.getDescription(),
                experience.getOwner().getId(), experience.getCreatedAt(), experience.getUpdatedAt());
    }
}
