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
        @Schema(description = "PUBLISHED once a release exists. These metadata fields still describe the working draft.") ExperienceStatus status,
        long chapterCount,
        long characterCount,
        @Schema(description = "Count of actual scenes in this experience; derived from persisted scene rows.") long sceneCount
) {
    public ExperienceResponse(UUID id, String title, String description, UUID ownerId, Instant createdAt, Instant updatedAt) {
        this(id, title, description, ownerId, createdAt, updatedAt, null, null, null, ExperienceStatus.DRAFT, 0, 0, 0);
    }

    static ExperienceResponse from(Experience experience, long chapterCount, long characterCount, long sceneCount) {
        return new ExperienceResponse(experience.getId(), experience.getTitle(), experience.getDescription(),
                experience.getOwner().getId(), experience.getCreatedAt(), experience.getUpdatedAt(),
                experience.getSummary(), experience.getTheme(), experience.getEstimatedMinutes(), experience.getStatus(),
                chapterCount, characterCount, sceneCount);
    }
}
