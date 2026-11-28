package com.kinopoisk.gateway.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class GatewayRoutesControllerTest {

    @Autowired
    private GatewayRoutesController controller;

    @Test
    @DisplayName("Список маршрутов шлюза не пуст и содержит целевые сервисы")
    void routesListIsNotEmpty() {
        List<Map<String, String>> routes = controller.routes().collectList().block();

        assertThat(routes).isNotNull().isNotEmpty();
        assertThat(routes).anySatisfy(route -> {
            assertThat(route).containsKeys("id", "uri", "path");
            assertThat(route.get("id")).isNotBlank();
        });
    }

    @Test
    @DisplayName("Путь маршрута извлекается из предиката Path")
    void routePathIsExtractedFromPredicate() {
        List<Map<String, String>> routes = controller.routes().collectList().block();

        assertThat(routes).isNotNull();
        assertThat(routes).anySatisfy(route -> {
            assertThat(route.get("id")).isEqualTo("catalog-service");
            assertThat(route.get("uri")).isEqualTo("lb://catalog-service");
            assertThat(route.get("path")).isEqualTo("/api/series/**");
        });
    }

    @Test
    @DisplayName("В шлюзе есть маршруты для фильмов, общего каталога и обложек")
    void movieAndPosterRoutesAreConfigured() {
        List<Map<String, String>> routes = controller.routes().collectList().block();

        assertThat(routes).isNotNull();
        assertThat(routes).anySatisfy(route -> {
            assertThat(route.get("id")).isEqualTo("catalog-movies");
            assertThat(route.get("path")).isEqualTo("/api/movies/**");
        });
        assertThat(routes).anySatisfy(route -> {
            assertThat(route.get("id")).isEqualTo("catalog-content");
            assertThat(route.get("path")).isEqualTo("/api/catalog/**");
        });
        assertThat(routes).anySatisfy(route -> {
            assertThat(route.get("id")).isEqualTo("catalog-posters");
            assertThat(route.get("path")).isEqualTo("/api/posters/**");
        });
    }
}
