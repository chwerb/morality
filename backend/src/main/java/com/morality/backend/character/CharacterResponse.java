package com.morality.backend.character;

import java.util.UUID;

public record CharacterResponse(UUID id, UUID experienceId, String name, String description) {

    static CharacterResponse from(Character character) {
        return new CharacterResponse(character.getId(), character.getExperience().getId(),
                character.getName(), character.getDescription());
    }
}
