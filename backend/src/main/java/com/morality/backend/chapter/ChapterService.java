package com.morality.backend.chapter;

import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ChapterService {

    private final ChapterRepository chapters;
    private final ExperienceService experiences;

    public ChapterService(ChapterRepository chapters, ExperienceService experiences) {
        this.chapters = chapters;
        this.experiences = experiences;
    }

    public List<ChapterResponse> list(UUID experienceId) {
        experiences.requireOwnedExperience(experienceId);
        return chapters.findAllByExperience_IdOrderByPositionAsc(experienceId)
                .stream().map(ChapterResponse::from).toList();
    }

    public ChapterResponse get(UUID experienceId, UUID id) {
        experiences.requireOwnedExperience(experienceId);
        return ChapterResponse.from(findChapter(experienceId, id));
    }

    @Transactional
    public ChapterResponse create(UUID experienceId, ChapterRequest request) {
        Experience experience = experiences.requireOwnedExperience(experienceId);
        if (chapters.existsByExperience_IdAndPosition(experienceId, request.position())) {
            throw positionConflict();
        }
        Chapter chapter = new Chapter(experience, request.title().strip(), request.description(), request.position());
        return ChapterResponse.from(chapters.saveAndFlush(chapter));
    }

    @Transactional
    public ChapterResponse update(UUID experienceId, UUID id, ChapterRequest request) {
        experiences.requireOwnedExperience(experienceId);
        Chapter chapter = findChapter(experienceId, id);
        if (chapters.existsByExperience_IdAndPositionAndIdNot(experienceId, request.position(), id)) {
            throw positionConflict();
        }
        chapter.updateDetails(request.title().strip(), request.description(), request.position());
        return ChapterResponse.from(chapters.saveAndFlush(chapter));
    }

    @Transactional
    public void delete(UUID experienceId, UUID id) {
        experiences.requireOwnedExperience(experienceId);
        chapters.delete(findChapter(experienceId, id));
        chapters.flush();
    }

    private Chapter findChapter(UUID experienceId, UUID id) {
        return chapters.findByIdAndExperience_Id(id, experienceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chapter not found in this experience"));
    }

    private ResponseStatusException positionConflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "A chapter already uses this position in the experience");
    }
}
