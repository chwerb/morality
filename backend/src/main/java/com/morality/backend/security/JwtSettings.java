package com.morality.backend.security;

import javax.crypto.SecretKey;

public record JwtSettings(SecretKey key, String issuer, long ttlSeconds) {
    public JwtSettings {
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("JWT_ISSUER must not be blank");
        }
        if (ttlSeconds < 60 || ttlSeconds > 86400) {
            throw new IllegalArgumentException("JWT_TTL_SECONDS must be between 60 and 86400");
        }
    }
}
