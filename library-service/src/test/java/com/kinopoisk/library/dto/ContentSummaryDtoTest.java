package com.kinopoisk.library.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(com.kinopoisk.library.service.TestCatalogClientConfig.class)
class ContentSummaryDtoTest {

    private static final String CATALOG_JSON = """
            {
              "id": 54,
              "title": "The Last of Us",
              "originalTitle": "The Last of Us",
              "description": "Постапокалипсис",
              "releaseYear": 2023,
              "country": "США",
              "status": "Завершён",
              "seasonsCount": 1,
              "episodesCount": 9,
              "episodeDuration": 55,
              "genres": ["Драма", "Фантастика"]
            }
            """;

    private static final String MOVIE_JSON = """
            {
              "id": 3,
              "title": "Тёмный рыцарь",
              "releaseYear": 2008,
              "country": "США",
              "status": "Вышел",
              "durationMinutes": 152,
              "genres": ["Боевик", "Криминал"]
            }
            """;

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    @DisplayName("Ответ каталога десериализуется, хотя поля available в нём нет")
    void deserializesCatalogResponseWithoutAvailableField() {
        ContentSummaryDto dto = jsonMapper.readValue(CATALOG_JSON, ContentSummaryDto.class);

        assertThat(dto.id()).isEqualTo(54L);
        assertThat(dto.title()).isEqualTo("The Last of Us");
        assertThat(dto.episodesCount()).isEqualTo(9);
        assertThat(dto.genres()).containsExactlyInAnyOrder("Драма", "Фантастика");
    }

    @Test
    @DisplayName("Фильм из каталога тоже десериализуется")
    void deserializesMovieResponse() {
        ContentSummaryDto dto = jsonMapper.readValue(MOVIE_JSON, ContentSummaryDto.class);

        assertThat(dto.id()).isEqualTo(3L);
        assertThat(dto.title()).isEqualTo("Тёмный рыцарь");
        assertThat(dto.durationMinutes()).isEqualTo(152);
    }

    @Test
    @DisplayName("Поле available по умолчанию трактуется как true для реального контента")
    void availableDefaultsToTrueForFetchedContent() {
        ContentSummaryDto dto = jsonMapper.readValue(CATALOG_JSON, ContentSummaryDto.class);

        assertThat(dto.available()).isTrue();
    }

    @Test
    @DisplayName("Неизвестные поля каталога не ломают десериализацию")
    void ignoresUnknownCatalogFields() {
        String json = """
                {"id": 1, "title": "X", "brandNewField": 42, "nested": {"a": 1}}
                """;

        ContentSummaryDto dto = jsonMapper.readValue(json, ContentSummaryDto.class);

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.title()).isEqualTo("X");
    }

    @Test
    @DisplayName("Резервный ответ помечает контент как недоступный")
    void unavailableSummaryIsMarkedAsNotAvailable() {
        ContentSummaryDto dto = ContentSummaryDto.unavailable(7L);

        assertThat(dto.id()).isEqualTo(7L);
        assertThat(dto.available()).isFalse();
        assertThat(dto.title()).contains("Недоступно");
    }
}
