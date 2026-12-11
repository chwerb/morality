package com.morality.backend.narrative;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface NarrativeSessionRepository extends Repository<NarrativeSession, UUID> {
    NarrativeSession save(NarrativeSession session);

    Optional<NarrativeSession> findByIdAndOwner_Id(UUID id, UUID ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from NarrativeSession s where s.id = :id and s.owner.id = :ownerId")
    Optional<NarrativeSession> lockOwned(UUID id, UUID ownerId);

    interface HistoryRow {
        UUID getSessionId();
        UUID getExperienceId();
        UUID getVersionId();
        int getVersionNumber();
        String getTitle();
        java.time.Instant getStartedAt();
        java.time.Instant getUpdatedAt();
        java.time.Instant getCompletedAt();
    }

    @Query("""
            select s.id as sessionId, v.experience.id as experienceId, v.id as versionId,
                v.versionNumber as versionNumber, v.title as title, s.startedAt as startedAt,
                s.updatedAt as updatedAt, s.completedAt as completedAt
            from NarrativeSession s join s.version v
            where s.owner.id = :ownerId order by s.updatedAt desc, s.id desc
            """)
    List<HistoryRow> history(UUID ownerId);
}
