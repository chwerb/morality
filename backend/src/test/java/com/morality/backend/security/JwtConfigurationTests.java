package com.morality.backend.security;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtConfigurationTests {
    private final JwtConfiguration configuration = new JwtConfiguration();

    @Test
    void rejectsMalformedAndShortSecretsWithoutEchoingThem() {
        assertThatThrownBy(() -> configuration.jwtSettings("invalid!", "morality", 3600))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("JWT_SECRET must be Base64 encoded");
        assertThatThrownBy(() -> configuration.jwtSettings(Base64.getEncoder().encodeToString(new byte[16]), "morality", 3600))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("at least 32 random bytes");
    }

    @Test
    void validatesIssuerAndBoundedTokenLifetime() {
        String secret = randomSecret();
        assertThatThrownBy(() -> configuration.jwtSettings(secret, " ", 3600)).hasMessageContaining("JWT_ISSUER");
        assertThatThrownBy(() -> configuration.jwtSettings(secret, "morality", 59)).hasMessageContaining("JWT_TTL_SECONDS");
        assertThatThrownBy(() -> configuration.jwtSettings(secret, "morality", 86401)).hasMessageContaining("JWT_TTL_SECONDS");
        assertThat(configuration.jwtSettings(secret, "morality", 3600).key().getEncoded()).hasSize(32);
    }

    private String randomSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
