package com.kinopoisk.gateway.filter;

import com.kinopoisk.gateway.security.JwtValidator;
import io.jsonwebtoken.Claims;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private static final String AUTH_HEADER = HttpHeaders.AUTHORIZATION;
    private static final String BEARER_PREFIX = "Bearer ";

    private static final List<String> PUBLIC_PATH_PREFIXES = List.of(
            "/api/users/register",
            "/api/users/login",
            "/api/series",
            "/api/movies",
            "/api/catalog",
            "/api/posters",
            "/api/reviews/content",
            "/api/reviews/ratings",
            "/actuator",
            "/swagger-ui",
            "/v3/api-docs",
            "/webjars",
            "/fallback",
            "/internal",
            "/api/gateway"
    );

    private final JwtValidator jwtValidator;

    public JwtAuthenticationFilter(JwtValidator jwtValidator) {
        this.jwtValidator = jwtValidator;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        ServerHttpRequest sanitized = request.mutate()
                .headers(headers -> {
                    headers.remove("X-User-Id");
                    headers.remove("X-User-Role");
                    headers.remove("X-Username");
                })
                .build();

        if (HttpMethod.OPTIONS.equals(request.getMethod())) {
            return chain.filter(exchange.mutate().request(sanitized).build());
        }

        String header = request.getHeaders().getFirst(AUTH_HEADER);
        boolean hasBearer = header != null && header.startsWith(BEARER_PREFIX);

        if (isPublic(path)) {
            // Публичный маршрут: токен не обязателен, но если он передан и валиден,
            // прокидываем идентичность — иначе сервисы не смогут отличить админа.
            if (!hasBearer) {
                return chain.filter(exchange.mutate().request(sanitized).build());
            }
            Optional<Claims> publicClaims = jwtValidator.validate(header.substring(BEARER_PREFIX.length()).trim());
            Optional<ServerHttpRequest> publicRequest = publicClaims
                    .flatMap(payload -> withIdentity(sanitized, payload));
            return chain.filter(exchange.mutate()
                    .request(publicRequest.orElse(sanitized))
                    .build());
        }

        if (!hasBearer) {
            return unauthorized(exchange, "Требуется заголовок Authorization: Bearer <token>");
        }

        String token = header.substring(BEARER_PREFIX.length()).trim();
        Optional<Claims> claims = jwtValidator.validate(token);
        if (claims.isEmpty()) {
            return unauthorized(exchange, "Токен недействителен или истёк");
        }

        Optional<ServerHttpRequest> authenticated = withIdentity(sanitized, claims.get());
        if (authenticated.isEmpty()) {
            return unauthorized(exchange, "Токен недействителен или истёк");
        }

        log.debug("Запрос авторизован: path={}", path);

        return chain.filter(exchange.mutate().request(authenticated.get()).build());
    }

    private Optional<ServerHttpRequest> withIdentity(ServerHttpRequest request, Claims payload) {
        Long userId;
        try {
            userId = Long.valueOf(payload.getSubject());
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
        String username = payload.get("username", String.class);
        String role = payload.get("role", String.class);
        return Optional.of(request.mutate()
                .header("X-User-Id", String.valueOf(userId))
                .header("X-Username", username == null ? "" : username)
                .header("X-User-Role", role == null ? "USER" : role)
                .build());
    }

    private boolean isPublic(String path) {
        return PUBLIC_PATH_PREFIXES.stream().anyMatch(path::startsWith);
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        String body = """
                {"status":401,"error":"Unauthorized","message":"%s","path":"%s"}"""
                .formatted(message, exchange.getRequest().getURI().getPath());

        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
