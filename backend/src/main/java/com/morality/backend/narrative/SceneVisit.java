package com.morality.backend.narrative;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "narrative_scene_visits", uniqueConstraints =
        @UniqueConstraint(name = "uk_narrative_visit_number", columnNames = {"session_id", "visit_number"}))
class SceneVisit {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_narrative_visit_session"))
    private NarrativeSession session;

    @Column(nullable = false, updatable = false)
    private long visitNumber;

    @Column(nullable = false, updatable = false)
    private UUID sceneId;

    @Column(nullable = false, updatable = false)
    private Instant visitedAt;

    // At most one decision per visit; a revisit to the same scene has its own row.
    private UUID choiceId;
    private Instant decidedAt;

    protected SceneVisit() { }

    SceneVisit(NarrativeSession session, Instant at) {
        this.session = session;
        visitNumber = session.visitNumber();
        sceneId = session.currentSceneId();
        visitedAt = at;
    }

    void recordDecision(UUID choiceId, Instant at) {
        this.choiceId = choiceId;
        decidedAt = at;
    }
}
