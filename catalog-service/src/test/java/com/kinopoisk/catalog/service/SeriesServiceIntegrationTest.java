package com.kinopoisk.catalog.service;

import com.kinopoisk.catalog.domain.Series;
import com.kinopoisk.catalog.dto.FilterOptionsDto;
import com.kinopoisk.catalog.dto.SeriesDto;
import com.kinopoisk.catalog.dto.SeriesPageDto;
import com.kinopoisk.catalog.exception.NotFoundException;
import com.kinopoisk.catalog.repository.SeriesRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class SeriesServiceIntegrationTest {

    @Autowired
    private SeriesService seriesService;

    @Autowired
    private SeriesRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        repository.saveAll(List.of(
                series("Во все тяжкие", 2008, "США", "Завершён", Set.of("Драма", "Криминал"), 5),
                series("Игра престолов", 2011, "США", "Завершён", Set.of("Фэнтези", "Драма"), 8),
                series("Тьма", 2017, "Германия", "Завершён", Set.of("Фантастика", "Триллер"), 3),
                series("Очень странные дела", 2016, "США", "Идёт", Set.of("Фантастика", "Ужасы"), 4),
                series("Слово пацана", 2023, "Россия", "Завершён", Set.of("Драма"), 1)
        ));
    }

    @Test
    @DisplayName("Поиск по подстроке названия находит нужный сериал")
    void searchByTitle() {
        SeriesPageDto result = seriesService.search("престол", null, null, null, null, null, 0, 10, null);

        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.content().get(0).title()).isEqualTo("Игра престолов");
    }

    @Test
    @DisplayName("Пустой поисковый запрос возвращает весь каталог с пагинацией")
    void searchWithoutQueryReturnsAll() {
        SeriesPageDto firstPage = seriesService.search(null, null, null, null, null, null, 0, 2, null);

        assertThat(firstPage.totalElements()).isEqualTo(5);
        assertThat(firstPage.content()).hasSize(2);
        assertThat(firstPage.totalPages()).isEqualTo(3);
        assertThat(firstPage.first()).isTrue();
        assertThat(firstPage.last()).isFalse();
    }

    @Test
    @DisplayName("Фильтр по жанру отдаёт только сериалы этого жанра")
    void filterByGenre() {
        SeriesPageDto result = seriesService.search(null, "Драма", null, null, null, null, 0, 20, null);

        assertThat(result.totalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("Фильтры по стране и статусу комбинируются")
    void filterByCountryAndStatus() {
        SeriesPageDto result = seriesService.search(null, null, "США", "Идёт", null, null, 0, 20, null);

        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.content().get(0).title()).isEqualTo("Очень странные дела");
    }

    @Test
    @DisplayName("Фильтр по диапазону годов работает включительно")
    void filterByYearRange() {
        SeriesPageDto result = seriesService.search(null, null, null, null, 2016, 2017, 0, 20, null);

        assertThat(result.totalElements()).isEqualTo(2);
    }

    @Test
    @DisplayName("Сортировка по названию по возрастанию")
    void sortByTitle() {
        SeriesPageDto result = seriesService.search(null, null, null, null, null, null, 0, 20, "title");

        assertThat(result.content()).extracting(SeriesDto::title)
                .isSortedAccordingTo(String::compareTo);
    }

    @Test
    @DisplayName("Список фильтров содержит жанры, страны и годы")
    void filterOptionsAreReturned() {
        FilterOptionsDto options = seriesService.getFilterOptions();

        assertThat(options.genres()).contains("Драма", "Фантастика");
        assertThat(options.countries()).containsExactlyInAnyOrder("США", "Германия", "Россия");
        assertThat(options.years()).containsExactly(2008, 2011, 2016, 2017, 2023);
    }

    @Test
    @DisplayName("Получение по id и по списку id")
    void getByIdAndBatch() {
        Long id = repository.findAll().get(0).getId();

        SeriesDto single = seriesService.getById(id);
        List<SeriesDto> batch = seriesService.getByIds(List.of(id));

        assertThat(single.id()).isEqualTo(id);
        assertThat(batch).hasSize(1);
    }

    @Test
    @DisplayName("Запрос несуществующего сериала даёт 404-ошибку")
    void getUnknownSeriesThrows() {
        assertThatThrownBy(() -> seriesService.getById(123456L))
                .isInstanceOf(NotFoundException.class);
    }

    private Series series(String title, Integer year, String country, String status,
                          Set<String> genres, Integer seasons) {
        return Series.builder()
                .title(title)
                .releaseYear(year)
                .country(country)
                .status(status)
                .genres(new HashSet<>(genres))
                .seasonsCount(seasons)
                .episodesCount(10)
                .createdAt(Instant.now())
                .build();
    }
}
