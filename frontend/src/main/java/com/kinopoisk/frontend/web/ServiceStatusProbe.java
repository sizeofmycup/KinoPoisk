package com.kinopoisk.frontend.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Map;

@Component
public class ServiceStatusProbe {

    private static final Logger log = LoggerFactory.getLogger(ServiceStatusProbe.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(2);

    private final RestClient client = RestClient.builder()
            .requestFactory(requestFactory())
            .build();

    private static SimpleClientHttpRequestFactory requestFactory() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(TIMEOUT);
        factory.setReadTimeout(TIMEOUT);
        return factory;
    }

    public ServiceStatus check(ServiceProbeTarget target) {
        long started = System.currentTimeMillis();
        try {
            Map<String, Object> body = client.get()
                    .uri(target.healthUrl())
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {
                    });

            String status = body == null ? "UNKNOWN" : String.valueOf(body.getOrDefault("status", "UNKNOWN"));
            return new ServiceStatus(target.displayName(), target.docsUrl(),
                    status, System.currentTimeMillis() - started);
        } catch (Exception ex) {
            log.debug("Сервис {} недоступен: {}", target.displayName(), ex.getMessage());
            return new ServiceStatus(target.displayName(), target.docsUrl(),
                    "DOWN", System.currentTimeMillis() - started);
        }
    }

    public record ServiceStatus(String name, String docsUrl, String status, long responseTimeMs) {

        public boolean isUp() {
            return "UP".equalsIgnoreCase(status);
        }

        public String cssClass() {
            return isUp() ? "status-up" : "status-down";
        }
    }
}
