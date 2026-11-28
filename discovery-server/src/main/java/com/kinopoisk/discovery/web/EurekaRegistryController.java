package com.kinopoisk.discovery.web;

import com.netflix.appinfo.InstanceInfo;
import com.netflix.discovery.shared.Applications;
import com.netflix.eureka.registry.PeerAwareInstanceRegistry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/registry")
@Tag(name = "Реестр сервисов", description = "Сервисы, зарегистрированные в Eureka")
public class EurekaRegistryController {

    private final PeerAwareInstanceRegistry registry;

    public EurekaRegistryController(PeerAwareInstanceRegistry registry) {
        this.registry = registry;
    }

    @GetMapping
    @Operation(summary = "Все приложения в реестре Eureka со статусами инстансов")
    public ResponseEntity<List<Map<String, Object>>> applications() {
        List<Map<String, Object>> result = new ArrayList<>();
        Applications applications = registry.getApplications();
        if (applications == null) {
            return ResponseEntity.ok(result);
        }
        applications.getRegisteredApplications().forEach(application -> {
            List<String> statuses = new ArrayList<>();
            application.getInstances().forEach(instance -> {
                InstanceInfo.InstanceStatus status = instance.getStatus();
                statuses.add(status == null ? "UNKNOWN" : status.name());
            });
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", application.getName());
            item.put("instances", application.getInstances().size());
            item.put("statuses", statuses);
            result.add(item);
        });
        return ResponseEntity.ok(result);
    }
}
