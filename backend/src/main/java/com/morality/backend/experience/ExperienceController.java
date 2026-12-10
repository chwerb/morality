package com.morality.backend.experience;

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
@RequestMapping("/api/experiences")
@Tag(name = "Experiences", description = "Authenticated writer experience management")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid request body or UUID", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "403", description = "The experience belongs to another writer", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
})
public class ExperienceController {

    private final ExperienceService experiences;

    public ExperienceController(ExperienceService experiences) {
        this.experiences = experiences;
    }

    @GetMapping
    @Operation(summary = "List my experiences", description = "Returns only the current writer's experiences, most recently updated first. Includes persistent metadata, lifecycle and counts derived from actual chapter, character and scene rows. Not a public catalogue.")
    @ApiResponse(responseCode = "200", description = "Writer's experiences, possibly empty")
    public List<ExperienceResponse> list() {
        return experiences.list();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an experience I own", description = "Returns flat metadata with real chapter, character and scene counts. Fetch chapters and characters from their nested endpoints. Unknown legacy metadata remains null; an empty scene set has count zero.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Experience metadata"),
            @ApiResponse(responseCode = "404", description = "Experience not found", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ExperienceResponse get(@PathVariable UUID id) {
        return experiences.get(id);
    }

    @PostMapping
    @Operation(summary = "Create an experience", description = "Assigns ownership to the authenticated writer and status DRAFT. Optional summary, theme and estimatedMinutes are persisted. PUBLISHED is rejected; use the publication endpoint after authoring.")
    @ApiResponse(responseCode = "201", description = "Experience created; Location identifies the resource")
    @ApiResponse(responseCode = "409", description = "Metadata writes cannot publish; use the publication endpoint", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<ExperienceResponse> create(@Valid @RequestBody ExperienceRequest request) {
        ExperienceResponse response = experiences.create(request);
        return ResponseEntity.created(URI.create("/api/experiences/" + response.id())).body(response);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace experience metadata", description = "Replaces title and description. Null/omitted summary, theme and estimatedMinutes preserve existing values for legacy compatibility. Ownership and lifecycle cannot be changed. PUBLISHED is rejected; DRAFT is only a compatibility assertion and never demotes published content.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Experience updated"),
            @ApiResponse(responseCode = "409", description = "Metadata writes cannot publish; use the publication endpoint", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Experience not found", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ExperienceResponse update(@PathVariable UUID id, @Valid @RequestBody ExperienceRequest request) {
        return experiences.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an empty experience", description = "Chapters and characters must be deleted explicitly first. Published experiences cannot be deleted.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Experience deleted"),
            @ApiResponse(responseCode = "404", description = "Experience not found", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Published experience or existing dependent content", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        experiences.delete(id);
        return ResponseEntity.noContent().build();
    }
}
