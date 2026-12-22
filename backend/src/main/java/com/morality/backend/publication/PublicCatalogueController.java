package com.morality.backend.publication;

import com.morality.backend.media.MediaService;
import com.morality.backend.publication.PublicationDtos.CatalogueEntry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Public catalogue", description = "No token required. Only published metadata and media referenced by retained releases are public.")
@RequestMapping("/api/public/experiences")
public class PublicCatalogueController {
    private final PublicationService publication;
    private final MediaService media;

    public PublicCatalogueController(PublicationService publication, MediaService media) {
        this.publication = publication;
        this.media = media;
    }

    @GetMapping
    @Operation(summary = "List the latest published experience metadata")
    @ApiResponse(responseCode = "200", description = "Latest releases, newest first")
    public List<CatalogueEntry> catalogue() {
        return publication.catalogue();
    }

    @GetMapping("/{experienceId}")
    @Operation(summary = "Get public experience metadata without story spoilers")
    @ApiResponse(responseCode = "200", description = "Metadata of the latest release")
    @ApiResponse(responseCode = "400", description = "Invalid experience UUID",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such published experience",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public CatalogueEntry details(@PathVariable UUID experienceId) {
        return publication.details(experienceId);
    }

    @GetMapping("/{experienceId}/media/{mediaId}/content")
    @Operation(summary = "Read an image referenced by a retained release of this experience")
    @ApiResponse(responseCode = "200", description = "Verified raster image bytes",
            content = {
                @Content(mediaType = "image/png", schema = @Schema(type = "string", format = "binary")),
                @Content(mediaType = "image/jpeg", schema = @Schema(type = "string", format = "binary")),
                @Content(mediaType = "image/gif", schema = @Schema(type = "string", format = "binary"))
            })
    @ApiResponse(responseCode = "400", description = "Invalid UUID",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Image is not published here or its bytes are unavailable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "500", description = "Storage unavailable",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<byte[]> content(@PathVariable UUID experienceId, @PathVariable UUID mediaId) {
        MediaService.Download image = media.publishedContent(experienceId, mediaId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(image.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .cacheControl(CacheControl.noStore()).body(image.bytes());
    }
}
