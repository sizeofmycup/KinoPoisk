package com.kinopoisk.gateway.security;

import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import io.jsonwebtoken.Claims;

import static org.assertj.core.api.Assertions.assertThat;

class JwtValidatorTest {

    private static final String SECRET = "test-secret-key-for-jwt-hs256-signing-must-be-long-enough-32b";

    private final JwtValidator validator = new JwtValidator(new JwtProperties(SECRET, "issuer"));

    @Test
    @DisplayName("Корректно подписанный токен проходит проверку и содержит данные пользователя")
    void validTokenIsAccepted() {
        String token = token(SECRET, 1L, "alice", "USER", Instant.now().plusSeconds(300));

        Optional<Claims> claims = validator.validate(token);

        assertThat(claims).isPresent();
        assertThat(claims.get().getSubject()).isEqualTo("1");
        assertThat(claims.get().get("username", String.class)).isEqualTo("alice");
        assertThat(claims.get().get("role", String.class)).isEqualTo("USER");
    }

    @Test
    @DisplayName("Токен с чужой подписью отклоняется")
    void tokenWithWrongSignatureIsRejected() {
        String token = token("another-secret-key-for-jwt-hs256-signing-long-enough-123", 1L, "alice", "USER",
                Instant.now().plusSeconds(300));

        assertThat(validator.validate(token)).isEmpty();
    }

    @Test
    @DisplayName("Просроченный токен отклоняется")
    void expiredTokenIsRejected() {
        String token = token(SECRET, 1L, "alice", "USER", Instant.now().minusSeconds(60));

        assertThat(validator.validate(token)).isEmpty();
    }

    @Test
    @DisplayName("Токен с чужим issuer отклоняется")
    void tokenWithWrongIssuerIsRejected() {
        String token = token(SECRET, 1L, "alice", "USER", Instant.now().plusSeconds(300), "another-issuer");

        assertThat(validator.validate(token)).isEmpty();
    }

    @Test
    @DisplayName("Пустой и мусорный токен отклоняются без исключений")
    void blankAndGarbageTokensAreRejected() {
        assertThat(validator.validate(null)).isEmpty();
        assertThat(validator.validate("")).isEmpty();
        assertThat(validator.validate("not-a-jwt")).isEmpty();
    }

    private String token(String secret, Long userId, String username, String role, Instant expiry) {
        return token(secret, userId, username, role, expiry, "issuer");
    }

    private String token(String secret, Long userId, String username, String role, Instant expiry, String issuer) {
        SecretKey key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .issuer(issuer)
                .claim("username", username)
                .claim("role", role)
                .issuedAt(Date.from(Instant.now().minusSeconds(5)))
                .expiration(Date.from(expiry))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }
}
