package com.kinopoisk.catalog.service;

import com.kinopoisk.catalog.domain.Movie;
import com.kinopoisk.catalog.dto.FilterOptionsDto;
import com.kinopoisk.catalog.dto.MovieDto;
import com.kinopoisk.catalog.dto.MoviePageDto;
import com.kinopoisk.catalog.exception.NotFoundException;
import com.kinopoisk.catalog.repository.MovieRepository;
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
class MovieServiceIntegrationTest {

    @Autowired
    private MovieService movieService;

    @Autowired
    private MovieRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        repository.saveAll(List.of(
                movie("Побег из Шоушенка", 1994, "США", "Вышел", Set.of("Драма"), 142),
                movie("Крёстный отец", 1972, "США", "Вышел", Set.of("Криминал", "Драма"), 175),
                movie("Паразиты", 2019, "Корея", "Вышел", Set.of("Драма"), 132),
                movie("1+1", 2014, "Франция", "Вышел", Set.of("Комедия"), 112)
        ));
    }

    @Test
    @DisplayName("Поиск по подстроке названия находит нужный фильм")
    void searchByTitle() {
        MoviePageDto result = movieService.search(" побег ", null, null, null, null, null, 0, 10, null);

        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.content().get(0).title()).isEqualTo("Побег из Шоушенка");
    }

    @Test
    @DisplayName("Пустой поисковый запрос возвращает весь каталог с пагинацией")
    void searchWithoutQueryReturnsAll() {
        MoviePageDto firstPage = movieService.search(null, null, null, null, null, null, 0, 2, null);

        assertThat(firstPage.totalElements()).isEqualTo(4);
        assertThat(firstPage.content()).hasSize(2);
        assertThat(firstPage.totalPages()).isEqualTo(2);
        assertThat(firstPage.first()).isTrue();
        assertThat(firstPage.last()).isFalse();
    }

    @Test
    @DisplayName("Фильтр по жанру отдаёт только фильмы этого жанра")
    void filterByGenre() {
        MoviePageDto result = movieService.search(null, "Драма", null, null, null, null, 0, 20, null);

        assertThat(result.totalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("Фильтр по стране и диапазону годов работает")
    void filterByCountryAndYears() {
        MoviePageDto result = movieService.search(null, null, "США", null, 1990, 2000, 0, 20, null);

        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.content().get(0).title()).isEqualTo("Побег из Шоушенка");
    }

    @Test
    @DisplayName("Сортировка по длительности по убыванию")
    void sortByDuration() {
        MoviePageDto result = movieService.search(null, null, null, null, null, null, 0, 20, "duration_desc");

        assertThat(result.content()).extracting(MovieDto::durationMinutes)
                .isSortedAccordingTo((a, b) -> Integer.compare(b, a));
    }

    @Test
    @DisplayName("Список фильтров содержит жанры, страны и годы")
    void filterOptionsAreReturned() {
        FilterOptionsDto options = movieService.getFilterOptions();

        assertThat(options.genres()).contains("Драма", "Комедия");
        assertThat(options.countries()).containsExactlyInAnyOrder("США", "Корея", "Франция");
        assertThat(options.years()).containsExactly(1972, 1994, 2014, 2019);
    }

    @Test
    @DisplayName("Получение по id и по списку id")
    void getByIdAndBatch() {
        Long id = repository.findAll().get(0).getId();

        MovieDto single = movieService.getById(id);
        List<MovieDto> batch = movieService.getByIds(List.of(id));

        assertThat(single.id()).isEqualTo(id);
        assertThat(batch).hasSize(1);
    }

    @Test
    @DisplayName("Запрос несуществующего фильма даёт 404-ошибку")
    void getUnknownMovieThrows() {
        assertThatThrownBy(() -> movieService.getById(123456L))
                .isInstanceOf(NotFoundException.class);
    }

    private Movie movie(String title, Integer year, String country, String status,
                        Set<String> genres, Integer duration) {
        return Movie.builder()
                .title(title)
                .originalTitle(title)
                .description("Описание фильма " + title)
                .releaseYear(year)
                .country(country)
                .status(status)
                .durationMinutes(duration)
                .genres(new HashSet<>(genres))
                .createdAt(Instant.now())
                .build();
    }
}
