package com.morality.backend.narrative;

import com.morality.backend.story.Appearance;
import com.morality.backend.story.SceneType;
import com.morality.backend.story.StoryDtos.BlockResponse;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class NarrativeDtos {
    private NarrativeDtos() { }

    public record StartRequest(@NotNull UUID experienceId) { }

    public record AdvanceRequest(@NotNull @Positive Long visitNumber, @NotNull UUID sceneId, UUID choiceId) { }

    public enum Status { IN_PROGRESS, COMPLETED }

    public record HistoryEntry(UUID sessionId, UUID experienceId, UUID versionId, int versionNumber, String title,
                               Status status, Instant startedAt, Instant updatedAt, Instant completedAt) { }

    public record Session(UUID sessionId, UUID experienceId, UUID versionId, int versionNumber, String title,
                          Status status, Instant startedAt, Instant updatedAt, Instant completedAt,
                          long visitNumber, CurrentScene scene) {
        Session(HistoryEntry entry, long visitNumber, CurrentScene scene) {
            this(entry.sessionId(), entry.experienceId(), entry.versionId(), entry.versionNumber(), entry.title(),
                    entry.status(), entry.startedAt(), entry.updatedAt(), entry.completedAt(), visitNumber, scene);
        }
    }

    public record CurrentScene(UUID id, String title, SceneType type, Appearance appearance,
                               List<BlockResponse> blocks, List<SceneCharacter> characters,
                               List<AvailableChoice> choices, boolean canContinue) { }

    public record SceneCharacter(UUID id, String name) { }

    public record AvailableChoice(UUID id, String label, int position) { }
}
