package com.morality.backend.media;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MediaAssetRepository extends JpaRepository<MediaAsset, UUID> {
    List<MediaAsset> findAllByExperience_IdOrderByCreatedAtAscIdAsc(UUID experienceId);
    Optional<MediaAsset> findByIdAndExperience_Id(UUID id, UUID experienceId);
    boolean existsByExperience_Id(UUID experienceId);
}
