package com.kinopoisk.catalog.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI catalogServiceOpenApi() {
        return new OpenAPI().info(new Info()
                .title("catalog-service API")
                .version("1.0.0")
                .description("Каталог сериалов: поиск, фильтры, пагинация")
                .contact(new Contact().name("Kinopoisk Serial Diary")));
    }
}
