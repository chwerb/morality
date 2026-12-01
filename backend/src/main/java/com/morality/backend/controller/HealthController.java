
package com.morality.backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.Map;

@RestController
@Tag(name = "Health", description = "Application health monitoring")
public class HealthController {

    @GetMapping("/api/health")
    @Operation(
        summary = "Check application status",
        description = "Verifies that the Morality API is running."
    )
    @ApiResponse(
        responseCode = "200",
        description = "Application is running successfully"
    )
    public Map<String, String> health() {
        return Map.of(
            "application", "Morality",
            "status", "UP"
        );
    }
}
