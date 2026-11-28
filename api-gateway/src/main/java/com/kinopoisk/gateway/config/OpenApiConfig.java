package com.kinopoisk.gateway.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI gatewayOpenApi() {
        final String schemeName = "bearerAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("Kinopoisk API Gateway")
                        .version("1.0.0")
                        .description("""
                                Единая точка входа в платформу «Дневник сериалов».

                                Шлюз маршрутизирует запросы к внутренним сервисам, проверяет JWT
                                и проксирует признаки пользователя (X-User-Id, X-Username, X-User-Role).

                                Проксируемые маршруты:
                                * /api/users/**    — пользователи, профили, регистрация и вход
                                * /api/series/**   — каталог сериалов, поиск, фильтры
                                * /api/library/**  — дневник просмотра: статусы, прогресс, избранное
                                * /api/reviews/**  — отзывы, оценки и средний рейтинг

                                Подробная документация операций находится в Swagger UI каждого сервиса.
                                """)
                        .contact(new Contact().name("Kinopoisk platform"))
                        .license(new License().name("Internal use")))
                .addSecurityItem(new SecurityRequirement().addList(schemeName))
                .components(new Components()
                        .addSecuritySchemes(schemeName, new SecurityScheme()
                                .name(schemeName)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
