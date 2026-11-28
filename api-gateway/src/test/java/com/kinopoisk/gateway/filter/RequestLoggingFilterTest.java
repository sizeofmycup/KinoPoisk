package com.kinopoisk.gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class RequestLoggingFilterTest {

    private final RequestLoggingFilter filter = new RequestLoggingFilter();

    @Test
    void propagatesIncomingRequestId() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/series").header(RequestLoggingFilter.HEADER, "req-42").build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = current -> {
            forwarded.set(current);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(forwarded.get()).isNotNull();
        assertThat(forwarded.get().getRequest().getHeaders().getFirst(RequestLoggingFilter.HEADER)).isEqualTo("req-42");
        assertThat(exchange.getResponse().getHeaders().getFirst(RequestLoggingFilter.HEADER)).isEqualTo("req-42");
    }

    @Test
    void generatesRequestIdWhenHeaderIsMissing() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/series").build());
        AtomicReference<String> forwardedId = new AtomicReference<>();
        GatewayFilterChain chain = current -> {
            forwardedId.set(current.getRequest().getHeaders().getFirst(RequestLoggingFilter.HEADER));
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(forwardedId.get()).isNotBlank();
        assertThat(exchange.getResponse().getHeaders().getFirst(RequestLoggingFilter.HEADER)).isEqualTo(forwardedId.get());
    }

    @Test
    void keepsRequestHeadersUntouchedOtherwise() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/series").header(HttpHeaders.ACCEPT, "application/json").build());
        AtomicReference<HttpHeaders> headers = new AtomicReference<>();
        GatewayFilterChain chain = current -> {
            headers.set(current.getRequest().getHeaders());
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(headers.get().getFirst(HttpHeaders.ACCEPT)).isEqualTo("application/json");
        assertThat(headers.get().getFirst(RequestLoggingFilter.HEADER)).isNotBlank();
    }
}
