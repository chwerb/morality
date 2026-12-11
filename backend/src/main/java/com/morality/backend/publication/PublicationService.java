package com.morality.backend.publication;

import com.morality.backend.chapter.ChapterResponse;
import com.morality.backend.chapter.ChapterService;
import com.morality.backend.character.CharacterResponse;
import com.morality.backend.character.CharacterService;
import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceService;
import com.morality.backend.experience.ExperienceStatus;
import com.morality.backend.media.MediaAsset;
import com.morality.backend.media.MediaAssetRepository;
import com.morality.backend.publication.PublicationDtos.*;
import com.morality.backend.story.StoryDtos.BlockResponse;
import com.morality.backend.storygraph.GraphDtos.GraphResponse;
import com.morality.backend.storygraph.GraphDtos.ValidationResponse;
import com.morality.backend.storygraph.StoryGraphService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class PublicationService {
    private final ExperienceService experiences;
    private final StoryGraphService graph;
    private final ChapterService chapters;
    private final CharacterService characters;
    private final MediaAssetRepository media;
    private final PublishedStoryRepository versions;
    private final ObjectMapper json;

    public PublicationService(ExperienceService experiences, StoryGraphService graph, ChapterService chapters,
                              CharacterService characters, MediaAssetRepository media,
                              PublishedStoryRepository versions, ObjectMapper json) {
        this.experiences = experiences;
        this.graph = graph;
        this.chapters = chapters;
        this.characters = characters;
        this.media = media;
        this.versions = versions;
        this.json = json;
    }

    public PublicationStatus status(UUID experienceId) {
        experiences.requireOwnedExperience(experienceId);
        VersionInfo latest = versions.latest(experienceId).orElse(null);
        return new PublicationStatus(experienceId, latest == null ? ExperienceStatus.DRAFT : ExperienceStatus.PUBLISHED, latest);
    }

    @Transactional
    public VersionInfo publish(UUID experienceId) {
        // All authoring writes acquire this same lock before reading/changing draft content.
        Experience experience = experiences.requireOwnedExperienceForUpdate(experienceId);
        ValidationResponse validation = graph.validate(experienceId);
        if (!validation.ready()) {
            throw new DraftNotReady(validation);
        }

        GraphResponse story = graph.getGraph(experienceId);
        Snapshot snapshot = new Snapshot(1, new Metadata(experience.getTitle(), experience.getDescription(),
                experience.getSummary(), experience.getTheme(), experience.getEstimatedMinutes()),
                chapters.list(experienceId), characters.list(experienceId), story);
        Set<MediaAsset> assets = story.blocks().stream().map(BlockResponse::mediaAssetId)
                .filter(Objects::nonNull).distinct().map(media::getReferenceById).collect(Collectors.toSet());

        int number = versions.latest(experienceId).map(VersionInfo::versionNumber).orElse(0) + 1;
        PublishedStoryVersion version = versions.save(new PublishedStoryVersion(
                experience, number, json.writeValueAsString(snapshot), assets));
        experience.markPublished();
        return version.info();
    }

    public List<CatalogueEntry> catalogue() {
        return versions.catalogue();
    }

    public CatalogueEntry details(UUID experienceId) {
        return versions.details(experienceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Published experience not found"));
    }

    // Store value DTOs only: never serialize JPA entities or resolve draft objects during future playback.
    private record Snapshot(int schemaVersion, Metadata metadata, List<ChapterResponse> chapters,
                            List<CharacterResponse> characters, GraphResponse graph) { }

    private record Metadata(String title, String description, String summary, String theme, Integer estimatedMinutes) { }

    static final class DraftNotReady extends RuntimeException {
        private final ValidationResponse validation;

        DraftNotReady(ValidationResponse validation) {
            super("Draft graph is not ready for publication");
            this.validation = validation;
        }

        ValidationResponse validation() {
            return validation;
        }
    }
}
