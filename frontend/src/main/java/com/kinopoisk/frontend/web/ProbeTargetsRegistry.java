package com.kinopoisk.frontend.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ProbeTargetsRegistry {

    private final List<ServiceProbeTarget> targets;

    public ProbeTargetsRegistry(
            @Value("${app.probe.config-server.health-url:http://localhost:8888/actuator/health}") String configHealth,
            @Value("${app.probe.config-server.docs-url:http://localhost:8888/swagger-ui/index.html}") String configDocs,
            @Value("${app.probe.discovery-server.health-url:http://localhost:8761/actuator/health}") String discoveryHealth,
            @Value("${app.probe.discovery-server.docs-url:http://localhost:8761/swagger-ui/index.html}") String discoveryDocs,
            @Value("${app.probe.api-gateway.health-url:http://localhost:8081/actuator/health}") String gatewayHealth,
            @Value("${app.probe.api-gateway.docs-url:http://localhost:8081/swagger-ui/index.html}") String gatewayDocs,
            @Value("${app.probe.user-service.health-url:http://localhost:8082/actuator/health}") String userHealth,
            @Value("${app.probe.user-service.docs-url:http://localhost:8082/swagger-ui/index.html}") String userDocs,
            @Value("${app.probe.catalog-service.health-url:http://localhost:8083/actuator/health}") String catalogHealth,
            @Value("${app.probe.catalog-service.docs-url:http://localhost:8083/swagger-ui/index.html}") String catalogDocs,
            @Value("${app.probe.library-service.health-url:http://localhost:8084/actuator/health}") String libraryHealth,
            @Value("${app.probe.library-service.docs-url:http://localhost:8084/swagger-ui/index.html}") String libraryDocs,
            @Value("${app.probe.review-service.health-url:http://localhost:8085/actuator/health}") String reviewHealth,
            @Value("${app.probe.review-service.docs-url:http://localhost:8085/swagger-ui/index.html}") String reviewDocs,
            @Value("${app.probe.frontend.health-url:http://localhost:8080/actuator/health}") String frontendHealth,
            @Value("${app.probe.frontend.docs-url:http://localhost:8080}") String frontendDocs) {
        this.targets = List.of(
                new ServiceProbeTarget("Config Server", configHealth, configDocs),
                new ServiceProbeTarget("Discovery Server (Eureka)", discoveryHealth, discoveryDocs),
                new ServiceProbeTarget("API Gateway", gatewayHealth, gatewayDocs),
                new ServiceProbeTarget("user-service", userHealth, userDocs),
                new ServiceProbeTarget("catalog-service", catalogHealth, catalogDocs),
                new ServiceProbeTarget("library-service", libraryHealth, libraryDocs),
                new ServiceProbeTarget("review-service", reviewHealth, reviewDocs),
                new ServiceProbeTarget("frontend", frontendHealth, frontendDocs)
        );
    }

    public List<ServiceProbeTarget> targets() {
        return targets;
    }
}
