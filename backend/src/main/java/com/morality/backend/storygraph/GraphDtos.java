package com.morality.backend.storygraph;

import com.morality.backend.story.StoryDtos.BlockResponse;
import com.morality.backend.story.StoryDtos.ChoiceResponse;
import com.morality.backend.story.StoryDtos.SceneResponse;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

public final class GraphDtos {
    private GraphDtos() {
    }

    public record StartSceneRequest(
            @Schema(description = "Scene in this experience; null clears the start scene") UUID startSceneId) {
    }

    public record StartSceneResponse(UUID experienceId, UUID startSceneId) {
    }

    public record GraphResponse(UUID experienceId, UUID startSceneId, List<SceneResponse> scenes,
                                List<BlockResponse> blocks, List<ChoiceResponse> choices) {
    }

    public record ValidationIssue(
            @Schema(description = "Stable machine-readable issue code") String code,
            @Schema(description = "Affected scene, or null for a story-wide issue") UUID sceneId,
            @Schema(description = "Affected choice, block, or destination, when applicable") UUID relatedId,
            String message) {
    }

    public record ValidationResponse(
            @Schema(description = "True only when every graph readiness check passes; this does not publish") boolean ready,
            List<ValidationIssue> issues) {
    }
}
