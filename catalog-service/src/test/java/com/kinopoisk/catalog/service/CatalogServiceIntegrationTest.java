package com.kinopoisk.catalog.service;

import com.kinopoisk.catalog.domain.Movie;
import com.kinopoisk.catalog.domain.Series;
import com.kinopoisk.catalog.dto.ContentCardDto;
import com.kinopoisk.catalog.dto.ContentPageDto;
import com.kinopoisk.catalog.dto.FilterOptionsDto;
import com.kinopoisk.catalog.repository.MovieRepository;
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

@SpringBootTest
@ActiveProfiles("test")
class CatalogServiceIntegrationTest {

    @Autowired
    private CatalogService catalogService;

    @Autowired
    private SeriesRepository seriesRepository;

    @Autowired
    private MovieRepository movieRepository;

    @BeforeEach
    void setUp() {
        seriesRepository.deleteAll();
        movieRepository.deleteAll();

        seriesRepository.saveAll(List.of(
                series("Во все тяжкие", 2008, "США", "Завершён", Set.of("Драма", "Криминал"), 5, 62),
                series("Игра престолов", 2011, "США", "Завершён", Set.of("Фэнтези", "Драма"), 8, 73),
                series("Тьма", 2017, "Германия", "Завершён", Set.of("Фантастика", "Триллер"), 3, 26)
        ));

        movieRepository.saveAll(List.of(
                movie("Побег из Шоушенка", 1994, "США", "Вышел", Set.of("Драма"), 142),
                movie("Матрица", 1999, "США", "Вышел", Set.of("Фантастика", "Боевик"), 136),
                movie("Крёстный отец", 1972, "США", "Вышел", Set.of("Драма", "Криминал"), 175)
        ));
    }

    @Test
    @DisplayName("Тип ALL возвращает общий список сериалов и фильмов")
    void allTypesReturnsSeriesAndMovies() {
        ContentPageDto page = catalogService.search("ALL", null, null, null, null, null, null, 0, 20, null);

        assertThat(page.totalElements()).isEqualTo(6);
        assertThat(page.content()).extracting(ContentCardDto::mediaType)
                .contains("SERIES", "MOVIE");
        assertThat(page.content().get(0).title()).isEqualTo("Тьма");
    }

    @Test
    @DisplayName("Фильтр типа SERIES оставляет только сериалы, MOVIE — только фильмы")
    void typeFilterReturnsSingleMediaType() {
        ContentPageDto series = catalogService.search("SERIES", null, null, null, null, null, null, 0, 20, null);
        ContentPageDto movies = catalogService.search("MOVIE", null, null, null, null, null, null, 0, 20, null);

        assertThat(series.totalElements()).isEqualTo(3);
        assertThat(series.content()).extracting(ContentCardDto::mediaType).containsOnly("SERIES");
        assertThat(series.content()).extracting(ContentCardDto::title)
                .containsExactly("Тьма", "Игра престолов", "Во все тяжкие");

        assertThat(movies.totalElements()).isEqualTo(3);
        assertThat(movies.content()).extracting(ContentCardDto::mediaType).containsOnly("MOVIE");
        assertThat(movies.content()).extracting(ContentCardDto::title)
                .containsExactly("Матрица", "Побег из Шоушенка", "Крёстный отец");
    }

    @Test
    @DisplayName("Неизвестный тип трактуется как ALL")
    void unknownTypeFallsBackToAll() {
        ContentPageDto page = catalogService.search("unknown", null, null, null, null, null, null, 0, 20, null);

        assertThat(page.totalElements()).isEqualTo(6);
    }

    @Test
    @DisplayName("Поиск по названию находит и сериал, и фильм")
    void searchMatchesBothTypes() {
        ContentPageDto matrix = catalogService.search("ALL", "матрица", null, null, null, null, null, 0, 20, null);
        ContentPageDto dark = catalogService.search("ALL", "тьма", null, null, null, null, null, 0, 20, null);

        assertThat(matrix.totalElements()).isEqualTo(1);
        assertThat(matrix.content().get(0).mediaType()).isEqualTo("MOVIE");
        assertThat(dark.totalElements()).isEqualTo(1);
        assertThat(dark.content().get(0).mediaType()).isEqualTo("SERIES");
    }

    @Test
    @DisplayName("Фильтр по жанру работает по обоим типам контента")
    void genreFilterSpansBothCatalogTables() {
        ContentPageDto fantasy = catalogService.search("ALL", null, "Фантастика", null, null, null, null, 0, 20, null);
        ContentPageDto drama = catalogService.search("ALL", null, "Драма", null, null, null, null, 0, 20, null);

        assertThat(fantasy.totalElements()).isEqualTo(2);
        assertThat(fantasy.content()).extracting(ContentCardDto::title)
                .containsExactlyInAnyOrder("Тьма", "Матрица");
        assertThat(drama.totalElements()).isEqualTo(4);
    }

    @Test
    @DisplayName("Страна, статус и диапазон годов комбинируются в общем списке")
    void countryStatusAndYearsAreCombined() {
        ContentPageDto usa = catalogService.search("ALL", null, null, "США", null, 1990, 2000, 0, 20, null);
        ContentPageDto completed = catalogService.search("ALL", null, null, "США", "Завершён", null, null, 0, 20, null);

        assertThat(usa.totalElements()).isEqualTo(2);
        assertThat(usa.content()).extracting(ContentCardDto::title)
                .containsExactlyInAnyOrder("Побег из Шоушенка", "Матрица");
        assertThat(completed.totalElements()).isEqualTo(2);
        assertThat(completed.content()).extracting(ContentCardDto::mediaType).containsOnly("SERIES");
    }

    @Test
    @DisplayName("Пагинация общего списка согласована с сортировкой")
    void paginationWorksAcrossBothTypes() {
        ContentPageDto first = catalogService.search("ALL", null, null, null, null, null, null, 0, 2, "year_asc");
        ContentPageDto second = catalogService.search("ALL", null, null, null, null, null, null, 1, 2, "year_asc");
        ContentPageDto last = catalogService.search("ALL", null, null, null, null, null, null, 2, 2, "year_asc");

        assertThat(first.content()).extracting(ContentCardDto::title)
                .containsExactly("Крёстный отец", "Побег из Шоушенка");
        assertThat(second.content()).extracting(ContentCardDto::title)
                .containsExactly("Матрица", "Во все тяжкие");
        assertThat(second.page()).isEqualTo(1);
        assertThat(second.totalPages()).isEqualTo(3);
        assertThat(second.first()).isFalse();
        assertThat(second.last()).isFalse();
        assertThat(last.content()).extracting(ContentCardDto::title)
                .containsExactly("Игра престолов", "Тьма");
        assertThat(last.last()).isTrue();
    }

    @Test
    @DisplayName("Сортировка по названию применяется к общему списку")
    void sortByTitleAcrossBothTypes() {
        ContentPageDto page = catalogService.search("ALL", null, null, null, null, null, null, 0, 20, "title");

        assertThat(page.content()).extracting(ContentCardDto::title)
                .isSortedAccordingTo(String::compareTo);
    }

    @Test
    @DisplayName("Карточки содержат жанры из своих таблиц и данные своего типа")
    void cardsContainGenresAndTypeSpecificFields() {
        ContentPageDto page = catalogService.search("ALL", null, null, null, null, null, null, 0, 20, null);

        ContentCardDto series = page.content().stream()
                .filter(item -> "Тьма".equals(item.title()))
                .findFirst().orElseThrow();
        ContentCardDto movie = page.content().stream()
                .filter(item -> "Побег из Шоушенка".equals(item.title()))
                .findFirst().orElseThrow();

        assertThat(series.genres()).containsExactlyInAnyOrder("Фантастика", "Триллер");
        assertThat(series.seasonsCount()).isEqualTo(3);
        assertThat(series.episodesCount()).isEqualTo(26);
        assertThat(series.durationMinutes()).isNull();

        assertThat(movie.genres()).containsExactlyInAnyOrder("Драма");
        assertThat(movie.durationMinutes()).isEqualTo(142);
        assertThat(movie.seasonsCount()).isNull();
    }

    @Test
    @DisplayName("Пустая выдача возвращает нулевую страницу без ошибок")
    void emptyResultReturnsZeroPage() {
        ContentPageDto page = catalogService.search("ALL", "нет такого фильма", null, null, null, null, null, 0, 12, null);

        assertThat(page.content()).isEmpty();
        assertThat(page.totalElements()).isZero();
        assertThat(page.totalPages()).isZero();
        assertThat(page.first()).isTrue();
        assertThat(page.last()).isTrue();
    }

    @Test
    @DisplayName("Фильтры объединяют значения сериалов и фильмов, а тип сужает список")
    void filterOptionsAreMergedAndTypeAware() {
        FilterOptionsDto all = catalogService.getFilterOptions("ALL");
        FilterOptionsDto movies = catalogService.getFilterOptions("MOVIE");
        FilterOptionsDto series = catalogService.getFilterOptions("SERIES");

        assertThat(all.genres()).contains("Драма", "Криминал", "Фантастика", "Боевик");
        assertThat(all.countries()).containsExactlyInAnyOrder("США", "Германия");
        assertThat(all.statuses()).containsExactlyInAnyOrder("Завершён", "Вышел");
        assertThat(all.years()).containsExactly(1972, 1994, 1999, 2008, 2011, 2017);

        assertThat(movies.statuses()).containsExactly("Вышел");
        assertThat(movies.genres()).contains("Боевик").doesNotContain("Фэнтези");

        assertThat(series.statuses()).containsExactly("Завершён");
        assertThat(series.countries()).containsExactlyInAnyOrder("США", "Германия");
        assertThat(series.genres()).contains("Фэнтези").doesNotContain("Боевик");
    }

    private Series series(String title, Integer year, String country, String status,
                          Set<String> genres, Integer seasons, Integer episodes) {
        return Series.builder()
                .title(title)
                .releaseYear(year)
                .country(country)
                .status(status)
                .genres(new HashSet<>(genres))
                .seasonsCount(seasons)
                .episodesCount(episodes)
                .episodeDuration(45)
                .createdAt(Instant.now())
                .build();
    }

    private Movie movie(String title, Integer year, String country, String status,
                        Set<String> genres, Integer duration) {
        return Movie.builder()
                .title(title)
                .releaseYear(year)
                .country(country)
                .status(status)
                .genres(new HashSet<>(genres))
                .durationMinutes(duration)
                .createdAt(Instant.now())
                .build();
    }
}
