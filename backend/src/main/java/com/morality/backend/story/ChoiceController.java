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
@RequestMapping("/api/experiences/{experienceId}/scenes/{sceneId}/choices")
@Tag(name = "Choices", description = "Decision edges with optional destinations while drafting")
public class ChoiceController {
    private final StoryService story;
    public ChoiceController(StoryService story) { this.story = story; }

    @GetMapping
    @Operation(summary = "List choices in ascending position order")
    @ApiResponse(responseCode = "200", description = "Ordered choices, possibly empty")
    public List<ChoiceResponse> list(@PathVariable UUID experienceId, @PathVariable UUID sceneId) {
        return story.listChoices(experienceId, sceneId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a choice within its scene")
    @ApiResponse(responseCode = "200", description = "choice")
    public ChoiceResponse get(@PathVariable UUID experienceId, @PathVariable UUID sceneId, @PathVariable UUID id) {
        return story.getChoice(experienceId, sceneId, id);
    }

    @PostMapping
    @Operation(summary = "Create a draft choice", description = "Positive positions must be unique within the scene; gaps are allowed. Only DECISION scenes accept choices. A null destination is allowed in drafts and reported by readiness validation.")
    @ApiResponse(responseCode = "201", description = "Created choice; Location header identifies it")
    public ResponseEntity<ChoiceResponse> create(@PathVariable UUID experienceId, @PathVariable UUID sceneId,
                                               @Valid @RequestBody ChoiceRequest request) {
        ChoiceResponse result = story.createChoice(experienceId, sceneId, request);
        return ResponseEntity.created(URI.create("/api/experiences/" + experienceId + "/scenes/" + sceneId + "/choices/" + result.id())).body(result);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace a choice", description = "Replaces every field, clearing omitted nullable properties. Only DECISION scenes accept choices. A null destination is allowed in drafts and reported by readiness validation.")
    @ApiResponse(responseCode = "200", description = "Updated choice")
    public ChoiceResponse update(@PathVariable UUID experienceId, @PathVariable UUID sceneId, @PathVariable UUID id,
                                @Valid @RequestBody ChoiceRequest request) {
        return story.updateChoice(experienceId, sceneId, id, request);
    }

    @PutMapping("/order")
    @Operation(summary = "Atomically reorder choices", description = "Send all current IDs exactly once; positions become contiguous starting at 1. Duplicate, missing, foreign or stale IDs are rejected without partial changes.")
    @ApiResponse(responseCode = "200", description = "choices in their new order")
    public List<ChoiceResponse> order(@PathVariable UUID experienceId, @PathVariable UUID sceneId,
                                    @Valid @RequestBody OrderRequest request) {
        return story.orderChoices(experienceId, sceneId, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a choice", description = "Does not renumber remaining choices.")
    @ApiResponse(responseCode = "204", description = "choice deleted")
    public ResponseEntity<Void> delete(@PathVariable UUID experienceId, @PathVariable UUID sceneId, @PathVariable UUID id) {
        story.deleteChoice(experienceId, sceneId, id); return ResponseEntity.noContent().build();
    }
}
