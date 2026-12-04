package com.morality.backend.storygraph;

import com.morality.backend.auth.ApiError;
import com.morality.backend.storygraph.GraphDtos.GraphResponse;
import com.morality.backend.storygraph.GraphDtos.StartSceneRequest;
import com.morality.backend.storygraph.GraphDtos.StartSceneResponse;
import com.morality.backend.storygraph.GraphDtos.ValidationResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/experiences/{experienceId}/story-graph")
@Tag(name = "Story graph", description = "Writer-owned draft graph retrieval, configuration and readiness checks")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Malformed request or invalid start scene", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "401", description = "Authentication required", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "403", description = "Experience belongs to another writer", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "404", description = "Experience not found", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
})
public class StoryGraphController {
    private final StoryGraphService graphs;

    public StoryGraphController(StoryGraphService graphs) {
        this.graphs = graphs;
    }

    @GetMapping
    @Operation(summary = "Retrieve the complete editable story graph", description = "Returns scenes, ordered blocks and ordered choices, including incomplete connections and node coordinates. Does not expose the graph publicly.")
    @ApiResponse(responseCode = "200", description = "Draft graph, possibly empty")
    public GraphResponse get(@PathVariable UUID experienceId) {
        return graphs.getGraph(experienceId);
    }

    @GetMapping("/start-scene")
    @Operation(summary = "Read the experience start scene", description = "An unconfigured draft has a null startSceneId.")
    @ApiResponse(responseCode = "200", description = "Current start-scene configuration")
    public StartSceneResponse getStartScene(@PathVariable UUID experienceId) {
        return graphs.getStartScene(experienceId);
    }

    @PutMapping("/start-scene")
    @Operation(summary = "Set or clear the experience start scene", description = "The scene must belong to the requested experience. Null clears configuration; incomplete drafts are allowed.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Start scene updated or cleared"),
            @ApiResponse(responseCode = "409", description = "Concurrent configuration conflict", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public StartSceneResponse setStartScene(@PathVariable UUID experienceId, @Valid @RequestBody StartSceneRequest request) {
        return graphs.setStartScene(experienceId, request);
    }

    @PostMapping("/validate")
    @Operation(summary = "Report draft graph readiness issues", description = "Read-only checks report invalid or missing start scene, invalid connections/references, decision scenes with fewer than two choices, ending outgoing connections and unreachable scenes. Returns 200 even when ready=false. Does not publish or block saving drafts; cycles are supported.")
    @ApiResponse(responseCode = "200", description = "Readiness flag and stable issue codes")
    public ValidationResponse validate(@PathVariable UUID experienceId) {
        return graphs.validate(experienceId);
    }
}
