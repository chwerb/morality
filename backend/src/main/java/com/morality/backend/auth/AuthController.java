package com.morality.backend.auth;

import com.morality.backend.auth.dto.AuthResponse;
import com.morality.backend.auth.dto.LoginRequest;
import com.morality.backend.auth.dto.RegisterRequest;
import com.morality.backend.auth.dto.UserResponse;
import com.morality.backend.security.CurrentUserService;
import com.morality.backend.user.Role;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Reader and writer registration, bearer login and the current account")
public class AuthController {
    private final AuthService auth;
    private final CurrentUserService currentUser;

    public AuthController(AuthService auth, CurrentUserService currentUser) {
        this.auth = auth;
        this.currentUser = currentUser;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a writer", description = "Public. Normalizes email and assigns WRITER; returns an access token.")
    @ApiResponse(responseCode = "201", description = "Writer created", content = @Content(schema = @Schema(implementation = AuthResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid fields or JSON", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Email already registered", content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return auth.register(request, Role.WRITER);
    }

    @PostMapping("/register-reader")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a reader", description = "Public. Always assigns READER; returns an access token.")
    @ApiResponse(responseCode = "201", description = "Reader created", content = @Content(schema = @Schema(implementation = AuthResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid fields or JSON", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Email already registered", content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AuthResponse registerReader(@Valid @RequestBody RegisterRequest request) {
        return auth.register(request, Role.READER);
    }

    @PostMapping("/login")
    @Operation(summary = "Log in", description = "Public. Unknown emails and incorrect passwords return the same 401 error.")
    @ApiResponse(responseCode = "200", description = "Authenticated", content = @Content(schema = @Schema(implementation = AuthResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid fields or JSON", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Invalid credentials", content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return auth.login(request);
    }

    @GetMapping("/me")
    @Operation(summary = "Get the authenticated account", description = "Requires a valid bearer token and an existing account.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Current account", content = @Content(schema = @Schema(implementation = UserResponse.class)))
    @ApiResponse(responseCode = "401", description = "Missing, invalid or expired token", content = @Content(schema = @Schema(implementation = ApiError.class)))
    public UserResponse me() {
        return UserResponse.from(currentUser.requireUser());
    }
}
