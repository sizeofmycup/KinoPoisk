package com.kinopoisk.configserver.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/config")
@Tag(name = "Конфигурации", description = "Файлы конфигурации, раздаваемые Config Server")
public class ConfigServerController {

    private final PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();

    @Value("${spring.cloud.config.server.native.search-locations:classpath:/configs}")
    private String searchLocations;

    @GetMapping("/files")
    @Operation(summary = "Список конфигурационных файлов, доступных в native-бэкенде")
    public ResponseEntity<List<Map<String, String>>> files() {
        List<Map<String, String>> result = new ArrayList<>();
        for (String location : searchLocations.split(",")) {
            String trimmed = location.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String pattern = trimmed.endsWith("/") ? trimmed + "**/*.{yml,yaml}" : trimmed + "/**/*.{yml,yaml}";
            try {
                Resource[] resources = resolver.getResources(pattern);
                for (Resource resource : resources) {
                    String filename = resource.getFilename();
                    if (filename == null) {
                        continue;
                    }
                    Map<String, String> item = new LinkedHashMap<>();
                    item.put("file", filename);
                    item.put("application", filename.substring(0, filename.lastIndexOf('.')));
                    item.put("location", trimmed);
                    result.add(item);
                }
            } catch (IOException ignored) {
            }
        }
        return ResponseEntity.ok(result);
    }
}
