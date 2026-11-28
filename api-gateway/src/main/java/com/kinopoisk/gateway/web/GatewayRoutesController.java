package com.kinopoisk.gateway.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.cloud.gateway.handler.predicate.PredicateDefinition;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.Map;
import java.util.Objects;

@RestController
@Tag(name = "Маршруты шлюза", description = "Проксируемые маршруты API-шлюза")
public class GatewayRoutesController {

    private final RouteDefinitionLocator routeDefinitionLocator;

    public GatewayRoutesController(RouteDefinitionLocator routeDefinitionLocator) {
        this.routeDefinitionLocator = routeDefinitionLocator;
    }

    @GetMapping("/api/gateway/routes")
    @Operation(summary = "Список маршрутов шлюза с целевыми сервисами")
    public Flux<Map<String, String>> routes() {
        return routeDefinitionLocator.getRouteDefinitions().map(this::toView);
    }

    private Map<String, String> toView(RouteDefinition definition) {
        String path = definition.getPredicates().stream()
                .filter(predicate -> "Path".equalsIgnoreCase(predicate.getName()))
                .map(PredicateDefinition::getArgs)
                .map(args -> args.get("_genkey_0"))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse("-");
        return Map.of(
                "id", definition.getId(),
                "uri", String.valueOf(definition.getUri()),
                "path", path);
    }
}
