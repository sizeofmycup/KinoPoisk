package com.kinopoisk.library.config;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class RequestTraceFilterTest {

    private final RequestTraceFilter filter = new RequestTraceFilter();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void propagatesIncomingRequestId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/library");
        request.addHeader(RequestTraceFilter.HEADER, "abc-123");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> traceIdInChain = new AtomicReference<>();
        FilterChain chain = (req, res) -> traceIdInChain.set(MDC.get(RequestTraceFilter.MDC_KEY));

        filter.doFilter(request, response, chain);

        assertThat(traceIdInChain.get()).isEqualTo("abc-123");
        assertThat(response.getHeader(RequestTraceFilter.HEADER)).isEqualTo("abc-123");
    }

    @Test
    void generatesRequestIdWhenHeaderIsMissing() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/library");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> traceIdInChain = new AtomicReference<>();
        FilterChain chain = (req, res) -> traceIdInChain.set(MDC.get(RequestTraceFilter.MDC_KEY));

        filter.doFilter(request, response, chain);

        assertThat(traceIdInChain.get()).isNotBlank();
        assertThat(response.getHeader(RequestTraceFilter.HEADER)).isEqualTo(traceIdInChain.get());
    }

    @Test
    void clearsMdcAfterRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/library");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });

        assertThat(MDC.get(RequestTraceFilter.MDC_KEY)).isNull();
    }

    @Test
    void skipsActuatorRequests() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/health");

        assertThat(filter.shouldNotFilter(request)).isTrue();
        assertThat(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/api/library"))).isFalse();
    }
}
