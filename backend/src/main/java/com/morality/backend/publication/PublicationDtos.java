package com.morality.backend.publication;

import com.morality.backend.experience.ExperienceStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

public final class PublicationDtos {
    private PublicationDtos() { }

    @Schema(description = "Immutable release identity. Pin future playback to versionId.")
    public record VersionInfo(UUID versionId, int versionNumber, Instant publishedAt) { }

    public record PublicationStatus(UUID experienceId, ExperienceStatus status, VersionInfo latestVersion) { }

    @Schema(description = "Public metadata from the latest release, excluding draft and narrative content.")
    public record CatalogueEntry(UUID id, String title, String summary, String theme, Integer estimatedMinutes,
                                 UUID versionId, int versionNumber, Instant publishedAt) { }
}
