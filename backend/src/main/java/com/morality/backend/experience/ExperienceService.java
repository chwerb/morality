package com.morality.backend.experience;

import com.morality.backend.chapter.ChapterRepository;
import com.morality.backend.character.CharacterRepository;
import com.morality.backend.security.CurrentUserService;
import com.morality.backend.story.SceneRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ExperienceService {

    private final ExperienceRepository experiences;
    private final ChapterRepository chapters;
    private final CharacterRepository characters;
    private final CurrentUserService currentUser;
    private final SceneRepository scenes;

    public ExperienceService(ExperienceRepository experiences, ChapterRepository chapters,
                             CharacterRepository characters, CurrentUserService currentUser, SceneRepository scenes) {
        this.experiences = experiences;
        this.chapters = chapters;
        this.characters = characters;
        this.currentUser = currentUser;
        this.scenes = scenes;
    }

    public List<ExperienceResponse> list() {
        return experiences.findAllByOwner_IdOrderByUpdatedAtDescIdAsc(currentUser.requireUserId())
                .stream().map(this::response).toList();
    }

    public ExperienceResponse get(UUID id) {
        return response(requireOwnedExperience(id));
    }

    @Transactional
    public ExperienceResponse create(ExperienceRequest request) {
        rejectPublishing(request);
        Experience experience = new Experience(request.title().strip(), request.description(), currentUser.requireUser());
        experience.updateMetadata(request.summary(), request.theme(), request.estimatedMinutes());
        return response(experiences.saveAndFlush(experience));
    }

    @Transactional
    public ExperienceResponse update(UUID id, ExperienceRequest request) {
        Experience experience = requireOwnedExperienceForUpdate(id);
        rejectPublishing(request);
        experience.updateDetails(request.title().strip(), request.description());
        experience.updateMetadata(request.summary(), request.theme(), request.estimatedMinutes());
        return response(experiences.saveAndFlush(experience));
    }

    @Transactional
    public void delete(UUID id) {
        Experience experience = requireOwnedExperienceForUpdate(id);
        if (experience.getStatus() == ExperienceStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Published experiences cannot be deleted");
        }
        if (chapters.existsByExperience_Id(id) || characters.existsByExperience_Id(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Delete the experience's chapters and characters before deleting the experience");
        }
        experiences.delete(experience);
        experiences.flush();
    }

    /** Shared ownership gate for experience metadata and all nested management operations. */
    public Experience requireOwnedExperience(UUID id) {
        UUID userId = currentUser.requireUserId();
        Experience experience = experiences.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experience not found"));
        return requireOwner(experience, userId);
    }

    /** All draft writes and publishing lock this parent row before accessing mutable content. */
    @Transactional
    public Experience requireOwnedExperienceForUpdate(UUID id) {
        UUID userId = currentUser.requireUserId();
        Experience experience = experiences.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experience not found"));
        return requireOwner(experience, userId);
    }

    private Experience requireOwner(Experience experience, UUID userId) {
        if (!experience.getOwner().getId().equals(userId)) {
            throw new AccessDeniedException("You do not own this experience");
        }
        return experience;
    }

    private ExperienceResponse response(Experience experience) {
        return ExperienceResponse.from(experience, chapters.countByExperience_Id(experience.getId()),
                characters.countByExperience_Id(experience.getId()), scenes.countByChapter_Experience_Id(experience.getId()));
    }

    private void rejectPublishing(ExperienceRequest request) {
        if (request.status() == ExperienceStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Use the publication endpoint; metadata cannot change publication status");
        }
    }
}
