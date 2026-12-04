package com.morality.backend.character;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Narrative role. Studio uses the corresponding lowercase value; this is not an account permission.")
public enum CharacterRole {
    PROTAGONIST,
    SUPPORTING,
    ANTAGONIST
}
