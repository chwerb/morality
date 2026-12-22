package com.morality.backend.publication;

import com.morality.backend.publication.PublicationDtos.PublicationStatus;
import com.morality.backend.publication.PublicationDtos.VersionInfo;
import com.morality.backend.storygraph.GraphDtos.ValidationResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@Tag(name = "Publishing", description = "Writers check readiness and publish immutable releases of their own experiences.")
@RequestMapping("/api/experiences/{experienceId}/publication")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "400", description = "Invalid experience UUID",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "401", description = "Authentication required", content = @Content())
@ApiResponse(responseCode = "403", description = "Another writer owns this experience", content = @Content())
@ApiResponse(responseCode = "404", description = "Experience not found",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class PublicationController {
    private final PublicationService publication;

    public PublicationController(PublicationService publication) {
        this.publication = publication;
    }

    @GetMapping
    @Operation(summary = "Get publication status and latest version for an owned experience")
    @ApiResponse(responseCode = "200", description = "Publication status, with no latest version for an unpublished draft")
    public PublicationStatus status(@PathVariable UUID experienceId) {
        return publication.status(experienceId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Publish the saved draft", description = "Revalidate under the experience write lock and append an immutable release. Every successful request creates a new version.")
    @ApiResponse(responseCode = "201", description = "Release created")
    @ApiResponse(responseCode = "409", description = "Concurrent or conflicting write",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Draft is not ready; no release created",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ValidationResponse.class)))
    public VersionInfo publish(@PathVariable UUID experienceId) {
        return publication.publish(experienceId);
    }

    @ExceptionHandler(PublicationService.DraftNotReady.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    public ValidationResponse notReady(PublicationService.DraftNotReady exception) {
        return exception.validation();
    }
}
