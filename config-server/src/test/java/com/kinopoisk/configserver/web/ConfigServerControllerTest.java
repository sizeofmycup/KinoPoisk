package com.kinopoisk.configserver.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigServerControllerTest {

    private static ConfigServerController controller(String searchLocations) {
        ConfigServerController controller = new ConfigServerController();
        ReflectionTestUtils.setField(controller, "searchLocations", searchLocations);
        return controller;
    }

    @Test
    void listsConfigurationFilesFromNativeBackend() {
        ResponseEntity<List<Map<String, String>>> response = controller("classpath:/configs").files();

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        List<String> files = response.getBody().stream().map(item -> item.get("file")).toList();
        assertThat(files).contains("application.yml", "api-gateway.yml", "user-service.yml");
    }

    @Test
    void derivesApplicationNameFromFileName() {
        ResponseEntity<List<Map<String, String>>> response = controller("classpath:/configs").files();

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody())
                .anySatisfy(item -> {
                    assertThat(item.get("file")).isEqualTo("user-service.yml");
                    assertThat(item.get("application")).isEqualTo("user-service");
                });
    }

    @Test
    void unknownLocationDoesNotBreakTheEndpoint() {
        ResponseEntity<List<Map<String, String>>> response = controller("file:/no/such/dir").files();

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isEmpty();
    }
}
