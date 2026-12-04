package com.morality.backend.chapter;

import com.morality.backend.auth.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/experiences/{experienceId}/chapters")
@Tag(name = "Chapters", description = "Chapters belonging to a writer-owned experience")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid request body or UUID", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "403", description = "The parent experience belongs to another writer", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "404", description = "Experience or chapter not found in the requested experience", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
})
public class ChapterController {

    private final ChapterService chapters;

    public ChapterController(ChapterService chapters) {
        this.chapters = chapters;
    }

    @GetMapping
    @Operation(summary = "List an experience's chapters", description = "Returns chapters in ascending position order after checking experience ownership.")
    @ApiResponse(responseCode = "200", description = "Chapters, possibly empty")
    public List<ChapterResponse> list(@PathVariable UUID experienceId) {
        return chapters.list(experienceId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a chapter in an experience I own")
    @ApiResponse(responseCode = "200", description = "Chapter metadata")
    public ChapterResponse get(@PathVariable UUID experienceId, @PathVariable UUID id) {
        return chapters.get(experienceId, id);
    }

    @PostMapping
    @Operation(summary = "Create a chapter", description = "The experience comes from the route. Position must be positive and unused within that experience; gaps are allowed.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Chapter created; Location identifies the resource"),
            @ApiResponse(responseCode = "409", description = "Chapter position already used or parent changed concurrently", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<ChapterResponse> create(@PathVariable UUID experienceId,
                                                 @Valid @RequestBody ChapterRequest request) {
        ChapterResponse response = chapters.create(experienceId, request);
        return ResponseEntity.created(URI.create("/api/experiences/" + experienceId + "/chapters/" + response.id()))
                .body(response);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace chapter metadata", description = "Replaces title, description and position. Does not move a chapter to another experience or renumber other chapters.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Chapter updated"),
            @ApiResponse(responseCode = "409", description = "Chapter position already used", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ChapterResponse update(@PathVariable UUID experienceId, @PathVariable UUID id,
                                  @Valid @RequestBody ChapterRequest request) {
        return chapters.update(experienceId, id, request);
    }

    @PutMapping("/reorder")
    @Operation(summary = "Atomically reorder all chapters", description = "Send every chapter ID exactly once in the desired order. Assigns contiguous positions 1..N in one transaction, including safe swaps. An empty list is valid only when the experience has no chapters. Chapter mutations are serialized for this experience; a stale membership list is rejected without changes.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "All chapters in the new order"),
            @ApiResponse(responseCode = "400", description = "Missing list, duplicate/null IDs, or the list does not match the experience's complete chapter set", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Concurrent write or persistence conflict; no partial reorder is committed", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public List<ChapterResponse> reorder(@PathVariable UUID experienceId,
                                         @Valid @RequestBody ChapterReorderRequest request) {
        return chapters.reorder(experienceId, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a chapter", description = "Requires ownership of the parent experience. Does not renumber the remaining chapters.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Chapter deleted"),
            @ApiResponse(responseCode = "409", description = "Chapter is referenced by dependent content", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<Void> delete(@PathVariable UUID experienceId, @PathVariable UUID id) {
        chapters.delete(experienceId, id);
        return ResponseEntity.noContent().build();
    }
}
