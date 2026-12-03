package com.morality.backend.auth;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

@Schema(description = "Authentication feature error; fieldErrors contains validation messages without rejected values")
public record ApiError(int status, String code, String message, Map<String, String> fieldErrors) {
    public static ApiError of(int status, String code, String message) {
        return new ApiError(status, code, message, Map.of());
    }
}
