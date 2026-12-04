package com.morality.backend.experience;

import com.morality.backend.chapter.ChapterRepository;
import com.morality.backend.character.CharacterRepository;
import com.morality.backend.security.CurrentUserService;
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

    public ExperienceService(ExperienceRepository experiences, ChapterRepository chapters,
                             CharacterRepository characters, CurrentUserService currentUser) {
        this.experiences = experiences;
        this.chapters = chapters;
        this.characters = characters;
        this.currentUser = currentUser;
    }

    public List<ExperienceResponse> list() {
        return experiences.findAllByOwner_IdOrderByUpdatedAtDescIdAsc(currentUser.requireUserId())
                .stream().map(ExperienceResponse::from).toList();
    }

    public ExperienceResponse get(UUID id) {
        return ExperienceResponse.from(requireOwnedExperience(id));
    }

    @Transactional
    public ExperienceResponse create(ExperienceRequest request) {
        Experience experience = new Experience(request.title().strip(), request.description(), currentUser.requireUser());
        return ExperienceResponse.from(experiences.saveAndFlush(experience));
    }

    @Transactional
    public ExperienceResponse update(UUID id, ExperienceRequest request) {
        Experience experience = requireOwnedExperience(id);
        experience.updateDetails(request.title().strip(), request.description());
        return ExperienceResponse.from(experiences.saveAndFlush(experience));
    }

    @Transactional
    public void delete(UUID id) {
        Experience experience = requireOwnedExperience(id);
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
        if (!experience.getOwner().getId().equals(userId)) {
            throw new AccessDeniedException("You do not own this experience");
        }
        return experience;
    }
}
