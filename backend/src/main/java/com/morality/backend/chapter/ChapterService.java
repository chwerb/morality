package com.morality.backend.chapter;

import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceService;
import com.morality.backend.story.SceneRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ChapterService {

    private final ChapterRepository chapters;
    private final ExperienceService experiences;
    private final SceneRepository scenes;

    public ChapterService(ChapterRepository chapters, ExperienceService experiences, SceneRepository scenes) {
        this.chapters = chapters;
        this.experiences = experiences;
        this.scenes = scenes;
    }

    public List<ChapterResponse> list(UUID experienceId) {
        experiences.requireOwnedExperience(experienceId);
        return chapters.findAllByExperience_IdOrderByPositionAsc(experienceId)
                .stream().map(this::response).toList();
    }

    public ChapterResponse get(UUID experienceId, UUID id) {
        experiences.requireOwnedExperience(experienceId);
        return response(findChapter(experienceId, id));
    }

    @Transactional
    public ChapterResponse create(UUID experienceId, ChapterRequest request) {
        Experience experience = experiences.requireOwnedExperienceForUpdate(experienceId);
        if (chapters.existsByExperience_IdAndPosition(experienceId, request.position())) {
            throw positionConflict();
        }
        Chapter chapter = new Chapter(experience, request.title().strip(), request.description(), request.position());
        return response(chapters.saveAndFlush(chapter));
    }

    @Transactional
    public ChapterResponse update(UUID experienceId, UUID id, ChapterRequest request) {
        experiences.requireOwnedExperienceForUpdate(experienceId);
        Chapter chapter = findChapter(experienceId, id);
        if (chapters.existsByExperience_IdAndPositionAndIdNot(experienceId, request.position(), id)) {
            throw positionConflict();
        }
        chapter.updateDetails(request.title().strip(), request.description(), request.position());
        return response(chapters.saveAndFlush(chapter));
    }

    @Transactional
    public void delete(UUID experienceId, UUID id) {
        experiences.requireOwnedExperienceForUpdate(experienceId);
        chapters.delete(findChapter(experienceId, id));
        chapters.flush();
    }

    @Transactional
    public List<ChapterResponse> reorder(UUID experienceId, ChapterReorderRequest request) {
        // Chapter create/update/delete use this same parent lock, preventing membership changes mid-reorder.
        experiences.requireOwnedExperienceForUpdate(experienceId);
        List<Chapter> existing = chapters.findAllByExperience_IdOrderByPositionAsc(experienceId);
        List<UUID> ids = request.chapterIds();
        Map<UUID, Chapter> byId = new HashMap<>();
        existing.forEach(chapter -> byId.put(chapter.getId(), chapter));
        if (ids == null || ids.size() != existing.size() || ids.stream().anyMatch(Objects::isNull)
                || new HashSet<>(ids).size() != ids.size() || !byId.keySet().containsAll(ids)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "chapterIds must contain every chapter in this experience exactly once");
        }

        // Immediate unique constraints would reject a direct 1 <-> 2 swap. Free the entire
        // positive range first, then assign final positions, inside the same transaction.
        for (int index = 0; index < existing.size(); index++) {
            existing.get(index).moveToPosition(-(index + 1));
        }
        chapters.flush();
        for (int index = 0; index < ids.size(); index++) {
            byId.get(ids.get(index)).moveToPosition(index + 1);
        }
        chapters.flush();
        return ids.stream().map(id -> response(byId.get(id))).toList();
    }

    private ChapterResponse response(Chapter chapter) {
        return ChapterResponse.from(chapter, scenes.countByChapter_Id(chapter.getId()));
    }

    private Chapter findChapter(UUID experienceId, UUID id) {
        return chapters.findByIdAndExperience_Id(id, experienceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chapter not found in this experience"));
    }

    private ResponseStatusException positionConflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "A chapter already uses this position in the experience");
    }
}
