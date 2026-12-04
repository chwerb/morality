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
        Instant updatedAt,
        @Schema(description = "Unknown legacy summary is null.", nullable = true) String summary,
        @Schema(description = "Free-text theme; unknown legacy theme is null.", nullable = true) String theme,
        @Schema(description = "Estimated whole minutes; unknown legacy duration is null.", nullable = true) Integer estimatedMinutes,
        @Schema(description = "Persisted lifecycle. New/legacy experiences are DRAFT; publishing is not implemented.") ExperienceStatus status,
        long chapterCount,
        long characterCount,
        @Schema(description = "Unknown (null) until actual scene records exist. Never a stored or fabricated count.", nullable = true) Long sceneCount
) {
    public ExperienceResponse(UUID id, String title, String description, UUID ownerId, Instant createdAt, Instant updatedAt) {
        this(id, title, description, ownerId, createdAt, updatedAt, null, null, null, ExperienceStatus.DRAFT, 0, 0, null);
    }

    static ExperienceResponse from(Experience experience, long chapterCount, long characterCount) {
        return new ExperienceResponse(experience.getId(), experience.getTitle(), experience.getDescription(),
                experience.getOwner().getId(), experience.getCreatedAt(), experience.getUpdatedAt(),
                experience.getSummary(), experience.getTheme(), experience.getEstimatedMinutes(), experience.getStatus(),
                chapterCount, characterCount, null);
    }
}
