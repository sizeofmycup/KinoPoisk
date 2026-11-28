package com.kinopoisk.discovery.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI discoveryServerOpenApi() {
        return new OpenAPI().info(new Info()
                .title("discovery-server API")
                .version("1.0.0")
                .description("Eureka Server: обнаружение и регистрация сервисов платформы")
                .contact(new Contact().name("Kinopoisk Serial Diary")));
    }
}
