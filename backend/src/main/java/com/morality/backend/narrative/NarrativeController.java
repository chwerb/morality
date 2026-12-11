package com.morality.backend.narrative;

import com.morality.backend.media.MediaService;
import com.morality.backend.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import static com.morality.backend.narrative.NarrativeDtos.*;

@RestController
@RequestMapping(NarrativeController.PATH)
@Tag(name = "Narrative execution")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "Missing or invalid bearer token", content = @Content)
@ApiResponse(responseCode = "400", description = "Invalid request or unavailable action",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "404", description = "Publication, owned session or current scene media not found",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class NarrativeController {
    static final String PATH = "/api/narrative/sessions";

    private final NarrativeService narrative;

    public NarrativeController(NarrativeService narrative) {
        this.narrative = narrative;
    }

    @PostMapping
    @Operation(summary = "Start a new attempt on the latest published version")
    @ApiResponse(responseCode = "201", description = "New attempt and its starting scene")
    public ResponseEntity<Session> start(@AuthenticationPrincipal UserPrincipal principal,
                                         @Valid @RequestBody StartRequest request) {
        return created(narrative.start(principal.id(), request.experienceId()));
    }

    @GetMapping
    @Operation(summary = "List your attempts, most recently updated first")
    @ApiResponse(responseCode = "200", description = "Attempt summaries without scene content")
    public List<HistoryEntry> history(@AuthenticationPrincipal UserPrincipal principal) {
        return narrative.history(principal.id());
    }

    @GetMapping("/{sessionId}")
    @Operation(summary = "Resume an attempt or retrieve its ending")
    @ApiResponse(responseCode = "200", description = "Current scene and allowed actions")
    public Session current(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID sessionId) {
        return narrative.current(principal.id(), sessionId);
    }

    @PostMapping("/{sessionId}/advance")
    @Operation(summary = "Continue or submit a choice from the specified current visit")
    @ApiResponse(responseCode = "200", description = "New visit and current scene")
    @ApiResponse(responseCode = "409", description = "Stale visit, completed attempt or concurrent write conflict",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public Session advance(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID sessionId,
                           @Valid @RequestBody AdvanceRequest request) {
        return narrative.advance(principal.id(), sessionId, request);
    }

    @PostMapping("/{sessionId}/restart")
    @Operation(summary = "Start an independent attempt on the original pinned version")
    @ApiResponse(responseCode = "201", description = "New attempt; original unchanged")
    public ResponseEntity<Session> restart(@AuthenticationPrincipal UserPrincipal principal,
                                           @PathVariable UUID sessionId) {
        return created(narrative.restart(principal.id(), sessionId));
    }

    @GetMapping("/{sessionId}/media/{mediaId}/content")
    @Operation(summary = "Download a current scene image from the pinned version")
    @ApiResponse(responseCode = "200", description = "Verified image bytes",
            content = {
                @Content(mediaType = "image/png", schema = @Schema(type = "string", format = "binary")),
                @Content(mediaType = "image/jpeg", schema = @Schema(type = "string", format = "binary")),
                @Content(mediaType = "image/gif", schema = @Schema(type = "string", format = "binary"))
            })
    public ResponseEntity<byte[]> content(@AuthenticationPrincipal UserPrincipal principal,
                                          @PathVariable UUID sessionId, @PathVariable UUID mediaId) {
        MediaService.Download image = narrative.content(principal.id(), sessionId, mediaId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(image.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .cacheControl(CacheControl.noStore()).body(image.bytes());
    }

    private ResponseEntity<Session> created(Session session) {
        return ResponseEntity.created(URI.create(PATH + "/" + session.sessionId())).body(session);
    }
}
