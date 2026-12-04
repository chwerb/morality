package com.morality.backend.story;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;

public final class StoryDtos {
    private StoryDtos() { }

    public record SceneRequest(@NotNull UUID chapterId, @NotBlank @Size(max = 160) String title,
                               @NotNull SceneType type,
                               @NotNull @DecimalMin("-100000") @DecimalMax("100000") Double positionX,
                               @NotNull @DecimalMin("-100000") @DecimalMax("100000") Double positionY,
                               UUID nextSceneId, @Valid Appearance appearance) { }
    public record BlockRequest(@NotNull BlockType type, @NotNull @Positive Integer position,
                               @Size(max = 20000) String content, UUID characterId,
                               UUID mediaAssetId, @Valid Appearance appearance) { }
    public record ChoiceRequest(@NotBlank @Size(max = 500) String label,
                                @NotNull @Positive Integer position, UUID destinationSceneId) { }
    public record OrderRequest(@NotNull @Size(max = 10000) List<@NotNull UUID> ids) { }

    public record SceneResponse(UUID id, UUID experienceId, UUID chapterId, String title, SceneType type,
                                double positionX, double positionY, UUID nextSceneId, Appearance appearance) {
        public static SceneResponse from(Scene s) {
            return new SceneResponse(s.getId(), s.getChapter().getExperience().getId(), s.getChapter().getId(),
                    s.getTitle(), s.getType(), s.getPositionX(), s.getPositionY(),
                    s.getNextScene() == null ? null : s.getNextScene().getId(), s.getAppearance());
        }
    }
    public record BlockResponse(UUID id, UUID sceneId, BlockType type, int position, String content,
                                UUID characterId, UUID mediaAssetId, Appearance appearance) {
        public static BlockResponse from(SceneBlock b) {
            return new BlockResponse(b.getId(), b.getScene().getId(), b.getType(), b.getPosition(), b.getContent(),
                    b.getCharacter() == null ? null : b.getCharacter().getId(),
                    b.getMediaAsset() == null ? null : b.getMediaAsset().getId(), b.getAppearance());
        }
    }
    public record ChoiceResponse(UUID id, UUID sceneId, String label, int position, UUID destinationSceneId) {
        public static ChoiceResponse from(Choice c) {
            return new ChoiceResponse(c.getId(), c.getScene().getId(), c.getLabel(), c.getPosition(),
                    c.getDestinationScene() == null ? null : c.getDestinationScene().getId());
        }
    }
}
