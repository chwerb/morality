package com.morality.backend.narrative;

import com.morality.backend.publication.PublishedStoryVersion;
import com.morality.backend.story.SceneType;
import com.morality.backend.story.StoryDtos.SceneResponse;
import com.morality.backend.user.User;
import jakarta.persistence.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static com.morality.backend.narrative.NarrativeDtos.Status;

@Entity
@Table(name = "narrative_sessions", indexes = @Index(name = "idx_narrative_owner_updated",
        columnList = "owner_id, updated_at, id"))
class NarrativeSession {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_narrative_owner"))
    private User owner;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_narrative_version"))
    private PublishedStoryVersion version;

    @Column(nullable = false)
    private UUID currentSceneId;

    @Column(nullable = false)
    private long visitNumber;

    @Column(nullable = false, updatable = false)
    private Instant startedAt;

    @Column(nullable = false)
    private Instant updatedAt;

    private Instant completedAt;

    protected NarrativeSession() { }

    NarrativeSession(User owner, PublishedStoryVersion version, SceneResponse start) {
        this.owner = owner;
        this.version = version;
        this.startedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        enter(start, startedAt);
    }

    void enter(SceneResponse scene, Instant at) {
        currentSceneId = scene.id();
        visitNumber++;
        updatedAt = at;
        if (scene.type() == SceneType.ENDING) {
            completedAt = at;
        }
    }

    UUID id() { return id; }
    PublishedStoryVersion version() { return version; }
    UUID currentSceneId() { return currentSceneId; }
    long visitNumber() { return visitNumber; }
    boolean completed() { return completedAt != null; }

    NarrativeDtos.HistoryEntry historyEntry() {
        return new NarrativeDtos.HistoryEntry(id, version.experienceId(), version.id(), version.versionNumber(),
                version.title(), completed() ? Status.COMPLETED : Status.IN_PROGRESS, startedAt, updatedAt, completedAt);
    }
}
