package com.kinopoisk.discovery.web;

import com.netflix.appinfo.InstanceInfo;
import com.netflix.discovery.shared.Application;
import com.netflix.discovery.shared.Applications;
import com.netflix.eureka.registry.PeerAwareInstanceRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EurekaRegistryControllerTest {

    private static Applications applications() {
        InstanceInfo instance = InstanceInfo.Builder.newBuilder()
                .setInstanceId("instance-1")
                .setAppName("TEST-SERVICE")
                .setStatus(InstanceInfo.InstanceStatus.UP)
                .build();
        Application application = new Application("TEST-SERVICE");
        application.addInstance(instance);
        Applications applications = new Applications();
        applications.addApplication(application);
        return applications;
    }

    @Test
    @SuppressWarnings("unchecked")
    void listsApplicationsFromServerRegistry() {
        PeerAwareInstanceRegistry registry = mock(PeerAwareInstanceRegistry.class);
        when(registry.getApplications()).thenReturn(applications());

        EurekaRegistryController controller = new EurekaRegistryController(registry);

        ResponseEntity<List<Map<String, Object>>> response = controller.applications();

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).hasSize(1);
        Map<String, Object> first = response.getBody().get(0);
        assertThat(first.get("name")).isEqualTo("TEST-SERVICE");
        assertThat(first.get("instances")).isEqualTo(1);
        assertThat((List<String>) first.get("statuses")).containsExactly("UP");
    }

    @Test
    void returnsEmptyListWhenRegistryIsUnavailable() {
        PeerAwareInstanceRegistry registry = mock(PeerAwareInstanceRegistry.class);
        when(registry.getApplications()).thenReturn(null);

        EurekaRegistryController controller = new EurekaRegistryController(registry);

        assertThat(controller.applications().getBody()).isEmpty();
    }
}
