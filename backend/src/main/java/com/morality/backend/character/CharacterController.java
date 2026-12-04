package com.morality.backend.character;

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
@RequestMapping("/api/experiences/{experienceId}/characters")
@Tag(name = "Characters", description = "Characters belonging to a writer-owned experience")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid request body, role (PROTAGONIST, SUPPORTING, ANTAGONIST only), or UUID", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "403", description = "The parent experience belongs to another writer", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "404", description = "Experience or character not found in the requested experience", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
})
public class CharacterController {

    private final CharacterService characters;

    public CharacterController(CharacterService characters) {
        this.characters = characters;
    }

    @GetMapping
    @Operation(summary = "List an experience's characters", description = "Returns character metadata including persisted narrative role, ordered by name then ID, after checking experience ownership.")
    @ApiResponse(responseCode = "200", description = "Characters, possibly empty")
    public List<CharacterResponse> list(@PathVariable UUID experienceId) {
        return characters.list(experienceId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a character in an experience I own", description = "Returns character metadata including persisted narrative role.")
    @ApiResponse(responseCode = "200", description = "Character metadata")
    public CharacterResponse get(@PathVariable UUID experienceId, @PathVariable UUID id) {
        return characters.get(experienceId, id);
    }

    @PostMapping
    @Operation(summary = "Create a character", description = "The parent experience is taken from the route and must belong to the authenticated writer. Role is PROTAGONIST, SUPPORTING or ANTAGONIST; omitted/null defaults to SUPPORTING for legacy clients.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Character created; Location identifies the resource"),
            @ApiResponse(responseCode = "409", description = "Parent changed concurrently", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<CharacterResponse> create(@PathVariable UUID experienceId,
                                                   @Valid @RequestBody CharacterRequest request) {
        CharacterResponse response = characters.create(experienceId, request);
        return ResponseEntity.created(URI.create("/api/experiences/" + experienceId + "/characters/" + response.id()))
                .body(response);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace character metadata", description = "Replaces name and description. Updates role when supplied; omitted/null role preserves its current value for legacy clients. Cannot move the character to another experience.")
    @ApiResponse(responseCode = "200", description = "Character updated")
    public CharacterResponse update(@PathVariable UUID experienceId, @PathVariable UUID id,
                                    @Valid @RequestBody CharacterRequest request) {
        return characters.update(experienceId, id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a character")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Character deleted"),
            @ApiResponse(responseCode = "409", description = "Character is referenced by dependent content", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<Void> delete(@PathVariable UUID experienceId, @PathVariable UUID id) {
        characters.delete(experienceId, id);
        return ResponseEntity.noContent().build();
    }
}
