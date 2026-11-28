package com.kinopoisk.gateway.filter;

import com.kinopoisk.gateway.security.JwtValidator;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class JwtAuthenticationFilterTest {

    private static final String SECRET = "test-secret-key-for-jwt-hs256-signing-must-be-long-enough-32b";

    @Autowired
    private JwtValidator jwtValidator;

    @Test
    @DisplayName("Запрос без токена к защищённому маршруту получает 401")
    void protectedRouteWithoutTokenIsRejected() {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtValidator);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/library").build());

        filter.filter(exchange, noopChain()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Некорректный токен к защищённому маршруту получает 401")
    void protectedRouteWithGarbageTokenIsRejected() {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtValidator);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/library")
                        .header("Authorization", "Bearer garbage.token.value")
                        .build());

        filter.filter(exchange, noopChain()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Публичный маршрут каталога доступен без токена")
    void publicRoutePassesWithoutToken() {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtValidator);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/series").build());

        Boolean[] chainCalled = {false};
        filter.filter(exchange, captureChain(new AtomicReference<>(), chainCalled)).block();

        assertThat(chainCalled[0]).isTrue();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    @DisplayName("Каталог фильмов, обложки и отзывы доступны без токена")
    void publicCatalogAndReviewRoutesPassWithoutToken() {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtValidator);

        for (String path : List.of("/api/movies", "/api/movies/1",
                "/api/catalog", "/api/catalog/filters", "/api/catalog?type=MOVIE",
                "/api/posters/series/1", "/api/reviews/content/SERIES/1",
                "/api/reviews/content/SERIES/1/rating", "/api/reviews/ratings?mediaType=SERIES&ids=1")) {
            MockServerWebExchange exchange = MockServerWebExchange.from(
                    MockServerHttpRequest.get(path).build());

            Boolean[] chainCalled = {false};
            filter.filter(exchange, captureChain(new AtomicReference<>(), chainCalled)).block();

            assertThat(chainCalled[0]).as(path).isTrue();
            assertThat(exchange.getResponse().getStatusCode()).as(path).isNull();
        }
    }

    @Test
    @DisplayName("Валидный токен добавляет заголовки X-User-Id, X-Username и X-User-Role")
    void validTokenAddsIdentityHeaders() {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtValidator);
        String token = token(42L, "alice", "USER");

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/library")
                        .header("Authorization", "Bearer " + token)
                        .build());

        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        filter.filter(exchange, captureChain(captured, new Boolean[]{false})).block();

        assertThat(captured.get()).isNotNull();
        assertThat(captured.get().getRequest().getHeaders().getFirst("X-User-Id")).isEqualTo("42");
        assertThat(captured.get().getRequest().getHeaders().getFirst("X-Username")).isEqualTo("alice");
        assertThat(captured.get().getRequest().getHeaders().getFirst("X-User-Role")).isEqualTo("USER");
    }

    @Test
    @DisplayName("Подделанные клиентом заголовки X-User-* удаляются, если токена нет")
    void spoofedIdentityHeadersAreRemoved() {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtValidator);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/users/register")
                        .header("X-User-Id", "999")
                        .build());

        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        filter.filter(exchange, captureChain(captured, new Boolean[]{false})).block();

        assertThat(captured.get().getRequest().getHeaders().getFirst("X-User-Id")).isNull();
    }

    @Test
    @DisplayName("Валидный токен администратора на публичном маршруте добавляет роль ADMIN")
    void publicRouteWithAdminTokenAddsIdentity() {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtValidator);
        String token = token(1L, "admin", "ADMIN");

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/series")
                        .header("Authorization", "Bearer " + token)
                        .build());

        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        filter.filter(exchange, captureChain(captured, new Boolean[]{false})).block();

        assertThat(captured.get()).isNotNull();
        assertThat(captured.get().getRequest().getHeaders().getFirst("X-User-Id")).isEqualTo("1");
        assertThat(captured.get().getRequest().getHeaders().getFirst("X-Username")).isEqualTo("admin");
        assertThat(captured.get().getRequest().getHeaders().getFirst("X-User-Role")).isEqualTo("ADMIN");
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    @DisplayName("Невалидный токен на публичном маршруте не добавляет идентичность")
    void publicRouteWithInvalidTokenStaysAnonymous() {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtValidator);

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/series")
                        .header("Authorization", "Bearer garbage.token.value")
                        .header("X-User-Role", "ADMIN")
                        .build());

        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        Boolean[] chainCalled = {false};
        filter.filter(exchange, captureChain(captured, chainCalled)).block();

        assertThat(chainCalled[0]).isTrue();
        assertThat(captured.get()).isNotNull();
        assertThat(captured.get().getRequest().getHeaders().getFirst("X-User-Id")).isNull();
        assertThat(captured.get().getRequest().getHeaders().getFirst("X-User-Role")).isNull();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    @DisplayName("Маршруты шлюза доступны без токена")
    void gatewayRoutesArePublic() {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtValidator);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/gateway/routes").build());

        Boolean[] chainCalled = {false};
        filter.filter(exchange, captureChain(new AtomicReference<>(), chainCalled)).block();

        assertThat(chainCalled[0]).isTrue();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    private GatewayFilterChain noopChain() {
        return exchange -> Mono.empty();
    }

    private GatewayFilterChain captureChain(AtomicReference<ServerWebExchange> captured, Boolean[] called) {
        return exchange -> {
            captured.set(exchange);
            called[0] = true;
            return Mono.empty();
        };
    }

    private String token(Long userId, String username, String role) {
        SecretKey key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .issuer("kinopoisk-user-service-test")
                .claim("username", username)
                .claim("role", role)
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plusSeconds(600)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }
}
