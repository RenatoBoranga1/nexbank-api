package com.renatoboranga.nexbank.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class SecurityConfigTest {

    private final SecurityConfig config = new SecurityConfig();

    @Test
    void rejectsMissingShortOrMalformedSecrets() {
        assertThatThrownBy(() -> config.jwtSecretKey(
                new JwtProperties("", "nexbank-api", Duration.ofMinutes(15))))
                .hasMessageContaining("256 bits");
        assertThatThrownBy(() -> config.jwtSecretKey(
                new JwtProperties("%%%", "nexbank-api", Duration.ofMinutes(15))))
                .hasMessageContaining("Base64");
    }

    @Test
    void acceptsRandom256BitSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        JwtProperties properties = new JwtProperties(
                Base64.getEncoder().encodeToString(bytes),
                "nexbank-api",
                Duration.ofMinutes(15));

        assertThat(config.jwtSecretKey(properties).getEncoded()).hasSize(32);
    }
}
