package com.kinopoisk.configserver.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI configServerOpenApi() {
        return new OpenAPI().info(new Info()
                .title("config-server API")
                .version("1.0.0")
                .description("Spring Cloud Config Server: централизованные конфигурации сервисов (native backend)")
                .contact(new Contact().name("Kinopoisk Serial Diary")));
    }
}
