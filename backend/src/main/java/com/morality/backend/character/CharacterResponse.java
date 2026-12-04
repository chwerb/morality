package com.morality.backend.character;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record CharacterResponse(UUID id, UUID experienceId, String name, String description,
                                @Schema(description = "Persisted narrative role; Studio maps it to lowercase.") CharacterRole role) {

    public CharacterResponse(UUID id, UUID experienceId, String name, String description) {
        this(id, experienceId, name, description, CharacterRole.SUPPORTING);
    }

    static CharacterResponse from(Character character) {
        return new CharacterResponse(character.getId(), character.getExperience().getId(),
                character.getName(), character.getDescription(), character.getRole());
    }
}
