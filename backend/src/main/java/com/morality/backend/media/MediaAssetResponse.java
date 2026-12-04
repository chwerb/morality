package com.morality.backend.media;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Owned media metadata; storage paths and generated storage keys are never exposed")
public record MediaAssetResponse(UUID id, UUID experienceId, String originalFilename, String contentType,
                                 long size, Instant createdAt, String contentUrl) {
    static MediaAssetResponse from(MediaAsset asset) {
        return new MediaAssetResponse(asset.getId(), asset.getExperience().getId(), asset.getOriginalFilename(),
                asset.getContentType(), asset.getSize(), asset.getCreatedAt(),
                "/api/experiences/" + asset.getExperience().getId() + "/media/" + asset.getId() + "/content");
    }
}
