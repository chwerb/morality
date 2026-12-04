package com.morality.backend.story;

import com.morality.backend.auth.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import static com.morality.backend.story.StoryDtos.*;

@RestController
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "Invalid body, UUID, appearance, order or connection rule", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(responseCode = "401", description = "Valid bearer token required", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class))),
    @ApiResponse(responseCode = "403", description = "Experience belongs to another writer", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class))),
    @ApiResponse(responseCode = "404", description = "Resource or reference not found in this parent experience/scene", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(responseCode = "409", description = "Duplicate position, referenced resource or concurrent relationship change", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
})
@RequestMapping("/api/experiences/{experienceId}/scenes")
@Tag(name = "Scenes", description = "Writer-owned dynamic narrative graph nodes")
public class SceneController {
    private final StoryService story;
    public SceneController(StoryService story) { this.story = story; }

    @GetMapping
    @Operation(summary = "List scenes", description = "Lists all experience scenes by UUID, not narrative traversal order. Chapter membership is included in each response.")
    @ApiResponse(responseCode = "200", description = "Scenes, possibly empty")
    public List<SceneResponse> list(@PathVariable UUID experienceId) { return story.listScenes(experienceId); }

    @GetMapping("/{sceneId}")
    @Operation(summary = "Get a scene")
    @ApiResponse(responseCode = "200", description = "Scene")
    public SceneResponse get(@PathVariable UUID experienceId, @PathVariable UUID sceneId) { return story.getScene(experienceId, sceneId); }

    @PostMapping
    @Operation(summary = "Create a draft scene", description = "Chapter and optional next scene must belong to this experience. Ending and decision scenes cannot have a default next scene. Missing paths are permitted while editing.")
    @ApiResponse(responseCode = "201", description = "Created scene; Location header identifies it")
    public ResponseEntity<SceneResponse> create(@PathVariable UUID experienceId, @Valid @RequestBody SceneRequest request) {
        SceneResponse result = story.createScene(experienceId, request);
        return ResponseEntity.created(URI.create("/api/experiences/" + experienceId + "/scenes/" + result.id())).body(result);
    }

    @PutMapping("/{sceneId}")
    @Operation(summary = "Replace a scene", description = "Replaces all fields, including nullable connections/appearance. Chapter may change only within this experience. Remove choices before changing away from DECISION.")
    @ApiResponse(responseCode = "200", description = "Updated scene")
    public SceneResponse update(@PathVariable UUID experienceId, @PathVariable UUID sceneId, @Valid @RequestBody SceneRequest request) {
        return story.updateScene(experienceId, sceneId, request);
    }

    @DeleteMapping("/{sceneId}")
    @Operation(summary = "Delete a scene and its blocks/choices", description = "Rejects external incoming connections with 409; clears start-scene configuration if this was the start. Does not silently disconnect other scenes.")
    @ApiResponse(responseCode = "204", description = "Scene deleted")
    public ResponseEntity<Void> delete(@PathVariable UUID experienceId, @PathVariable UUID sceneId) {
        story.deleteScene(experienceId, sceneId); return ResponseEntity.noContent().build();
    }
}
