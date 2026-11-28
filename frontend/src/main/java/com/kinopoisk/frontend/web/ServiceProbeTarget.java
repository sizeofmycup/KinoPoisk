package com.kinopoisk.frontend.web;

public enum ServiceProbeTarget {

    CONFIG_SERVER("Config Server", "http://localhost:8888/actuator/health", "http://localhost:8888/swagger-ui/index.html"),
    DISCOVERY_SERVER("Discovery Server (Eureka)", "http://localhost:8761/actuator/health",
            "http://localhost:8761/swagger-ui/index.html"),
    API_GATEWAY("API Gateway", "http://localhost:8081/actuator/health", "http://localhost:8081/swagger-ui/index.html"),
    USER_SERVICE("user-service", "http://localhost:8082/actuator/health", "http://localhost:8082/swagger-ui/index.html"),
    CATALOG_SERVICE("catalog-service", "http://localhost:8083/actuator/health", "http://localhost:8083/swagger-ui/index.html"),
    LIBRARY_SERVICE("library-service", "http://localhost:8084/actuator/health", "http://localhost:8084/swagger-ui/index.html"),
    REVIEW_SERVICE("review-service", "http://localhost:8085/actuator/health", "http://localhost:8085/swagger-ui/index.html"),
    FRONTEND("frontend", "http://localhost:8080/actuator/health", "http://localhost:8080");

    private final String displayName;
    private final String healthUrl;
    private final String docsUrl;

    ServiceProbeTarget(String displayName, String healthUrl, String docsUrl) {
        this.displayName = displayName;
        this.healthUrl = healthUrl;
        this.docsUrl = docsUrl;
    }

    public String displayName() {
        return displayName;
    }

    public String healthUrl() {
        return healthUrl;
    }

    public String docsUrl() {
        return docsUrl;
    }
}
