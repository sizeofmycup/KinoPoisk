package com.kinopoisk.library.service;

import com.kinopoisk.library.client.CatalogClient;
import com.kinopoisk.library.dto.ContentSummaryDto;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.List;
import java.util.Set;

@TestConfiguration
public class TestCatalogClientConfig {

    @Bean
    @Primary
    public CatalogClient catalogClient() {
        return new CatalogClient() {
            @Override
            public ContentSummaryDto getSeries(Long id) {
                return series(id);
            }

            @Override
            public List<ContentSummaryDto> getSeriesByIds(List<Long> ids) {
                return ids.stream().map(TestCatalogClientConfig::series).toList();
            }

            @Override
            public ContentSummaryDto getMovie(Long id) {
                return movie(id);
            }

            @Override
            public List<ContentSummaryDto> getMoviesByIds(List<Long> ids) {
                return ids.stream().map(TestCatalogClientConfig::movie).toList();
            }
        };
    }

    private static ContentSummaryDto series(Long id) {
        return new ContentSummaryDto(id, "Сериал #" + id, "Series #" + id, "Описание",
                2020, null, "США", "Идёт", 3, 30, 45, null, Set.of("Драма"), true);
    }

    private static ContentSummaryDto movie(Long id) {
        return new ContentSummaryDto(id, "Фильм #" + id, "Movie #" + id, "Описание",
                2020, null, "США", "Вышел", null, null, null, 120, Set.of("Драма"), true);
    }
}
