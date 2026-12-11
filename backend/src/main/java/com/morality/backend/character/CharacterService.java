package com.morality.backend.character;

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
public class CharacterService {

    private final CharacterRepository characters;
    private final ExperienceService experiences;

    public CharacterService(CharacterRepository characters, ExperienceService experiences) {
        this.characters = characters;
        this.experiences = experiences;
    }

    public List<CharacterResponse> list(UUID experienceId) {
        experiences.requireOwnedExperience(experienceId);
        return characters.findAllByExperience_IdOrderByNameAscIdAsc(experienceId)
                .stream().map(CharacterResponse::from).toList();
    }

    public CharacterResponse get(UUID experienceId, UUID id) {
        experiences.requireOwnedExperience(experienceId);
        return CharacterResponse.from(findCharacter(experienceId, id));
    }

    @Transactional
    public CharacterResponse create(UUID experienceId, CharacterRequest request) {
        Experience experience = experiences.requireOwnedExperienceForUpdate(experienceId);
        Character character = new Character(experience, request.name().strip(), request.description(), request.role());
        return CharacterResponse.from(characters.saveAndFlush(character));
    }

    @Transactional
    public CharacterResponse update(UUID experienceId, UUID id, CharacterRequest request) {
        experiences.requireOwnedExperienceForUpdate(experienceId);
        Character character = findCharacter(experienceId, id);
        character.updateDetails(request.name().strip(), request.description(), request.role());
        return CharacterResponse.from(characters.saveAndFlush(character));
    }

    @Transactional
    public void delete(UUID experienceId, UUID id) {
        experiences.requireOwnedExperienceForUpdate(experienceId);
        characters.delete(findCharacter(experienceId, id));
        characters.flush();
    }

    private Character findCharacter(UUID experienceId, UUID id) {
        return characters.findByIdAndExperience_Id(id, experienceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Character not found in this experience"));
    }
}
