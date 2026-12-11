package com.morality.backend.media;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MediaAssetRepository extends JpaRepository<MediaAsset, UUID> {
    List<MediaAsset> findAllByExperience_IdOrderByCreatedAtAscIdAsc(UUID experienceId);
    Optional<MediaAsset> findByIdAndExperience_Id(UUID id, UUID experienceId);
    boolean existsByExperience_Id(UUID experienceId);

    @Query("""
            select distinct asset from PublishedStoryVersion version join version.media asset
            where version.experience.id = :experienceId
                and asset.experience.id = :experienceId and asset.id = :mediaId
            """)
    Optional<MediaAsset> findPublished(UUID experienceId, UUID mediaId);

    @Query("""
            select asset from PublishedStoryVersion version join version.media asset
            where version.id = :versionId and asset.id = :mediaId
                and asset.experience.id = version.experience.id
            """)
    Optional<MediaAsset> findInVersion(UUID versionId, UUID mediaId);
}
