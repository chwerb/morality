package com.morality.backend.publication;

import com.morality.backend.publication.PublicationDtos.CatalogueEntry;
import com.morality.backend.publication.PublicationDtos.VersionInfo;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Intentionally no version update/delete surface.
public interface PublishedStoryRepository extends Repository<PublishedStoryVersion, UUID> {
    PublishedStoryVersion save(PublishedStoryVersion version);

    Optional<PublishedStoryVersion> findFirstByExperience_IdOrderByVersionNumberDesc(UUID experienceId);

    @Query("""
            select new com.morality.backend.publication.PublicationDtos$VersionInfo(v.id, v.versionNumber, v.publishedAt)
            from PublishedStoryVersion v where v.experience.id = :experienceId
            order by v.versionNumber desc limit 1
            """)
    Optional<VersionInfo> latest(UUID experienceId);

    String CATALOGUE = """
            select new com.morality.backend.publication.PublicationDtos$CatalogueEntry(
                v.experience.id, v.title, v.summary, v.theme, v.estimatedMinutes, v.id, v.versionNumber, v.publishedAt)
            from PublishedStoryVersion v
            where not exists (select 1 from PublishedStoryVersion newer
                where newer.experience.id = v.experience.id and newer.versionNumber > v.versionNumber)
            """;

    @Query(CATALOGUE + " order by v.publishedAt desc, v.experience.id")
    List<CatalogueEntry> catalogue();

    @Query(CATALOGUE + " and v.experience.id = :experienceId")
    Optional<CatalogueEntry> details(UUID experienceId);

}
