package com.morality.backend.narrative;

import com.morality.backend.media.MediaService;
import com.morality.backend.publication.PublishedStoryRepository;
import com.morality.backend.publication.PublishedStoryVersion;
import com.morality.backend.story.SceneType;
import com.morality.backend.story.StoryDtos.SceneResponse;
import com.morality.backend.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static com.morality.backend.narrative.NarrativeDtos.*;

@Service
@Transactional(readOnly = true)
public class NarrativeService {
    private final NarrativeSessionRepository sessions;
    private final SceneVisitRepository visits;
    private final PublishedStoryRepository versions;
    private final UserRepository users;
    private final MediaService media;
    private final ObjectMapper json;

    public NarrativeService(NarrativeSessionRepository sessions, SceneVisitRepository visits,
                            PublishedStoryRepository versions, UserRepository users, MediaService media, ObjectMapper json) {
        this.sessions = sessions;
        this.visits = visits;
        this.versions = versions;
        this.users = users;
        this.media = media;
        this.json = json;
    }

    @Transactional
    public Session start(UUID ownerId, UUID experienceId) {
        PublishedStoryVersion latest = versions.findFirstByExperience_IdOrderByVersionNumberDesc(experienceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Published experience not found"));
        return createAttempt(ownerId, latest);
    }

    @Transactional
    public Session restart(UUID ownerId, UUID sessionId) {
        return createAttempt(ownerId, owned(ownerId, sessionId).version());
    }

    public Session current(UUID ownerId, UUID sessionId) {
        NarrativeSession session = owned(ownerId, sessionId);
        return response(session, snapshot(session.version()));
    }

    public List<HistoryEntry> history(UUID ownerId) {
        return sessions.history(ownerId).stream().map(row -> new HistoryEntry(row.getSessionId(),
                row.getExperienceId(), row.getVersionId(), row.getVersionNumber(), row.getTitle(),
                row.getCompletedAt() == null ? Status.IN_PROGRESS : Status.COMPLETED,
                row.getStartedAt(), row.getUpdatedAt(), row.getCompletedAt())).toList();
    }

    @Transactional
    public Session advance(UUID ownerId, UUID sessionId, AdvanceRequest request) {
        // Check the submitted visit only after taking the row lock: concurrent retries see the committed cursor.
        NarrativeSession session = sessions.lockOwned(sessionId, ownerId).orElseThrow(NarrativeService::notFound);
        if (session.completed() || session.visitNumber() != request.visitNumber()
                || !session.currentSceneId().equals(request.sceneId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Session is completed or the visit is stale");
        }

        StorySnapshot story = snapshot(session.version());
        SceneResponse source = story.scene(session.currentSceneId());
        SceneResponse destination = destination(story, source, request.choiceId());
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        if (request.choiceId() != null) {
            SceneVisit visit = visits.findBySession_IdAndVisitNumber(session.id(), session.visitNumber())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Visit unavailable"));
            visit.recordDecision(request.choiceId(), now);
        }
        session.enter(destination, now);
        visits.save(new SceneVisit(session, now));
        return response(session, story);
    }

    public MediaService.Download content(UUID ownerId, UUID sessionId, UUID mediaId) {
        NarrativeSession session = owned(ownerId, sessionId);
        boolean shown = snapshot(session.version()).blocks(session.currentSceneId()).stream()
                .anyMatch(block -> mediaId.equals(block.mediaAssetId()));
        if (!shown) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Session media not found");
        }
        return media.versionContent(session.version().id(), mediaId);
    }

    private Session createAttempt(UUID ownerId, PublishedStoryVersion version) {
        StorySnapshot story = snapshot(version);
        NarrativeSession session = sessions.save(new NarrativeSession(users.getReferenceById(ownerId), version,
                story.scene(story.graph().startSceneId())));
        HistoryEntry entry = session.historyEntry();
        visits.save(new SceneVisit(session, entry.startedAt()));
        return new Session(entry, session.visitNumber(), story.currentScene(session.currentSceneId()));
    }

    private NarrativeSession owned(UUID ownerId, UUID sessionId) {
        return sessions.findByIdAndOwner_Id(sessionId, ownerId).orElseThrow(NarrativeService::notFound);
    }

    private StorySnapshot snapshot(PublishedStoryVersion version) {
        StorySnapshot story;
        try {
            story = json.readValue(version.snapshot(), StorySnapshot.class);
        } catch (JacksonException exception) {
            throw StorySnapshot.unavailable();
        }
        if (story == null || story.schemaVersion() != 1 || story.graph() == null
                || !version.experienceId().equals(story.graph().experienceId())) {
            throw StorySnapshot.unavailable();
        }
        return story;
    }

    private SceneResponse destination(StorySnapshot story, SceneResponse source, UUID choiceId) {
        if (source.type() == SceneType.ENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An ending cannot advance");
        }
        if (source.type() == SceneType.DECISION) {
            UUID destination = story.choices(source.id()).stream()
                    .filter(choice -> choice.id().equals(choiceId)).findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Select a choice from the current scene")).destinationSceneId();
            return story.scene(destination);
        }
        if (choiceId != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This scene only allows Continue");
        }
        return story.scene(source.nextSceneId());
    }

    private Session response(NarrativeSession session, StorySnapshot story) {
        return new Session(session.historyEntry(), session.visitNumber(), story.currentScene(session.currentSceneId()));
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found");
    }
}
