package com.kinopoisk.library.client;

import com.kinopoisk.library.dto.ContentSummaryDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogClientFallbackFactoryTest {

    private final CatalogClientFallbackFactory factory = new CatalogClientFallbackFactory();

    @Test
    @DisplayName("При недоступности каталога отдаётся сериал-заглушка")
    void fallbackReturnsUnavailableSummary() {
        CatalogClient client = factory.create(new IOException("catalog down"));

        ContentSummaryDto dto = client.getSeries(5L);

        assertThat(dto.id()).isEqualTo(5L);
        assertThat(dto.available()).isFalse();
        assertThat(dto.title()).contains("Недоступно");
    }

    @Test
    @DisplayName("При недоступности каталога фильм тоже помечается как недоступный")
    void fallbackReturnsUnavailableMovie() {
        CatalogClient client = factory.create(new IOException("catalog down"));

        ContentSummaryDto dto = client.getMovie(5L);

        assertThat(dto.id()).isEqualTo(5L);
        assertThat(dto.available()).isFalse();
    }

    @Test
    @DisplayName("Пакетный запрос отдаёт заглушку для каждого идентификатора")
    void fallbackReturnsUnavailableSummariesForBatch() {
        CatalogClient client = factory.create(new IOException("catalog down"));

        List<ContentSummaryDto> series = client.getSeriesByIds(List.of(1L, 2L, 3L));
        List<ContentSummaryDto> movies = client.getMoviesByIds(List.of(1L, 2L, 3L));

        assertThat(series).hasSize(3);
        assertThat(series).allMatch(dto -> !dto.available());
        assertThat(movies).hasSize(3);
        assertThat(movies).allMatch(dto -> !dto.available());
    }
}
