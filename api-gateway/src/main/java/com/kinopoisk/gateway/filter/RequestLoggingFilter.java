package com.kinopoisk.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Component
public class RequestLoggingFilter implements GlobalFilter, Ordered {

    public static final String HEADER = "X-Request-Id";

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String incoming = exchange.getRequest().getHeaders().getFirst(HEADER);
        String requestId = (incoming == null || incoming.isBlank()) ? UUID.randomUUID().toString() : incoming;
        String method = exchange.getRequest().getMethod().name();
        String path = exchange.getRequest().getPath().value();
        long startedAt = System.nanoTime();

        ServerWebExchange mutated = exchange.mutate()
                .request(request -> request.headers(headers -> headers.set(HEADER, requestId)))
                .build();
        mutated.getResponse().getHeaders().set(HEADER, requestId);

        return chain.filter(mutated)
                .doOnSuccess(ignored -> logCompleted(requestId, method, path, mutated, startedAt))
                .doOnError(error -> log.warn("{} {} -> ERROR ({}) requestId={} error={}",
                        method, path, elapsedMs(startedAt), requestId, error.toString()));
    }

    private void logCompleted(String requestId, String method, String path,
                              ServerWebExchange exchange, long startedAt) {
        Integer status = exchange.getResponse().getStatusCode() == null
                ? null
                : exchange.getResponse().getStatusCode().value();
        log.info("{} {} -> {} ({} ms) requestId={}", method, path, status, elapsedMs(startedAt), requestId);
    }

    private long elapsedMs(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000L;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
