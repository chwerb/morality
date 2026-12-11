package com.morality.backend.media;

import com.morality.backend.auth.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/experiences/{experienceId}/media")
@Tag(name = "Story media", description = "Writer-owned persistent raster image uploads")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid UUID or missing file", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "403", description = "Another writer owns the experience", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "404", description = "Experience or media not found", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
})
public class MediaController {
    private final MediaService media;
    public MediaController(MediaService media) { this.media = media; }

    @GetMapping
    @Operation(summary = "List owned experience media")
    @ApiResponse(responseCode = "200", description = "Media ordered by upload time then ID")
    public List<MediaAssetResponse> list(@PathVariable UUID experienceId) { return media.list(experienceId); }

    @GetMapping("/{id}")
    @Operation(summary = "Get media metadata")
    @ApiResponse(responseCode = "200", description = "Metadata with authenticated content URL")
    public MediaAssetResponse get(@PathVariable UUID experienceId, @PathVariable UUID id) { return media.get(experienceId, id); }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a persistent image", description = "Multipart file part named file. PNG, JPEG and GIF only; verified signature and decoded pixels, at most 10 MiB, 8192 per side and 16 million pixels. Client MIME and paths are never trusted.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Uploaded; Location identifies metadata"),
            @ApiResponse(responseCode = "413", description = "Upload exceeds size limit", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "415", description = "Unsupported or undecodable image", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Parent changed concurrently", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Storage unavailable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<MediaAssetResponse> upload(@PathVariable UUID experienceId, @RequestPart("file") MultipartFile file) {
        MediaAssetResponse result = media.upload(experienceId, file);
        return ResponseEntity.created(URI.create("/api/experiences/" + experienceId + "/media/" + result.id())).body(result);
    }

    @GetMapping("/{id}/content")
    @Operation(summary = "Download owned media bytes", description = "Requires bearer authentication. Angular should fetch a Blob with its authorization interceptor, then create an object URL; a bare img URL cannot attach a bearer header.")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Original image bytes", content = @Content(mediaType = "application/octet-stream", schema = @Schema(type = "string", format = "binary"))),
            @ApiResponse(responseCode = "500", description = "Storage unavailable", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))})
    public ResponseEntity<byte[]> content(@PathVariable UUID experienceId, @PathVariable UUID id) {
        MediaService.Download result = media.content(experienceId, id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(result.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(result.filename(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .cacheControl(CacheControl.noStore()).body(result.bytes());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete unreferenced media", description = "Metadata deletion commits before file cleanup. Media referenced by a draft block or any published version returns 409 and retains both metadata and bytes.")
    @ApiResponses({@ApiResponse(responseCode = "204", description = "Deleted"), @ApiResponse(responseCode = "409", description = "Media is still referenced", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))})
    public ResponseEntity<Void> delete(@PathVariable UUID experienceId, @PathVariable UUID id) {
        media.delete(experienceId, id);
        return ResponseEntity.noContent().build();
    }
}
