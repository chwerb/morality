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
@RequestMapping("/api/experiences/{experienceId}/scenes/{sceneId}/blocks")
@Tag(name = "Scene blocks", description = "Dynamic plain-text content with optional character/media references and safe appearance tokens")
public class BlockController {
    private final StoryService story;
    public BlockController(StoryService story) { this.story = story; }

    @GetMapping
    @Operation(summary = "List blocks in ascending position order")
    @ApiResponse(responseCode = "200", description = "Ordered blocks, possibly empty")
    public List<BlockResponse> list(@PathVariable UUID experienceId, @PathVariable UUID sceneId) {
        return story.listBlocks(experienceId, sceneId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a block within its scene")
    @ApiResponse(responseCode = "200", description = "block")
    public BlockResponse get(@PathVariable UUID experienceId, @PathVariable UUID sceneId, @PathVariable UUID id) {
        return story.getBlock(experienceId, sceneId, id);
    }

    @PostMapping
    @Operation(summary = "Create a draft block", description = "Positive positions must be unique within the scene; gaps are allowed. Character and media references must belong to this experience. Text is plain content, not trusted HTML.")
    @ApiResponse(responseCode = "201", description = "Created block; Location header identifies it")
    public ResponseEntity<BlockResponse> create(@PathVariable UUID experienceId, @PathVariable UUID sceneId,
                                               @Valid @RequestBody BlockRequest request) {
        BlockResponse result = story.createBlock(experienceId, sceneId, request);
        return ResponseEntity.created(URI.create("/api/experiences/" + experienceId + "/scenes/" + sceneId + "/blocks/" + result.id())).body(result);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace a block", description = "Replaces every field, clearing omitted nullable properties. Character and media references must belong to this experience. Text is plain content, not trusted HTML.")
    @ApiResponse(responseCode = "200", description = "Updated block")
    public BlockResponse update(@PathVariable UUID experienceId, @PathVariable UUID sceneId, @PathVariable UUID id,
                                @Valid @RequestBody BlockRequest request) {
        return story.updateBlock(experienceId, sceneId, id, request);
    }

    @PutMapping("/order")
    @Operation(summary = "Atomically reorder blocks", description = "Send all current IDs exactly once; positions become contiguous starting at 1. Duplicate, missing, foreign or stale IDs are rejected without partial changes.")
    @ApiResponse(responseCode = "200", description = "blocks in their new order")
    public List<BlockResponse> order(@PathVariable UUID experienceId, @PathVariable UUID sceneId,
                                    @Valid @RequestBody OrderRequest request) {
        return story.orderBlocks(experienceId, sceneId, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a block", description = "Does not renumber remaining blocks.")
    @ApiResponse(responseCode = "204", description = "block deleted")
    public ResponseEntity<Void> delete(@PathVariable UUID experienceId, @PathVariable UUID sceneId, @PathVariable UUID id) {
        story.deleteBlock(experienceId, sceneId, id); return ResponseEntity.noContent().build();
    }
}
