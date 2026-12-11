package com.morality.backend.narrative;

import org.springframework.data.repository.Repository;

import java.util.Optional;
import java.util.UUID;

interface SceneVisitRepository extends Repository<SceneVisit, UUID> {
    SceneVisit save(SceneVisit visit);

    Optional<SceneVisit> findBySession_IdAndVisitNumber(UUID sessionId, long visitNumber);
}
