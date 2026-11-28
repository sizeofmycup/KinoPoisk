package com.kinopoisk.library.service;

import com.kinopoisk.library.domain.LibraryEntry;
import com.kinopoisk.library.domain.MediaType;
import com.kinopoisk.library.domain.WatchStatus;
import com.kinopoisk.library.dto.LibraryEntryDto;
import com.kinopoisk.library.dto.LibraryEntryRequest;
import com.kinopoisk.library.dto.LibraryStatsDto;
import com.kinopoisk.library.exception.BadRequestException;
import com.kinopoisk.library.exception.ConflictException;
import com.kinopoisk.library.exception.NotFoundException;
import com.kinopoisk.library.repository.LibraryEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestCatalogClientConfig.class)
class LibraryServiceIntegrationTest {

    private static final Long USER_ID = 1L;

    @Autowired
    private LibraryService libraryService;

    @Autowired
    private LibraryEntryRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private LibraryEntryRequest series(Long contentId, WatchStatus status, Integer season, Integer episode) {
        return new LibraryEntryRequest(MediaType.SERIES, contentId, status, season, episode, null);
    }

    @Test
    @DisplayName("Создание записи с прогрессом и проверка обогащения данными каталога")
    void createEntryWithProgress() {
        LibraryEntryDto created = libraryService.create(USER_ID,
                new LibraryEntryRequest(MediaType.SERIES, 10L, WatchStatus.WATCHING, 2, 5, "Отличный сериал"));

        assertThat(created.id()).isNotNull();
        assertThat(created.status()).isEqualTo(WatchStatus.WATCHING);
        assertThat(created.contentType()).isEqualTo(MediaType.SERIES);
        assertThat(created.contentId()).isEqualTo(10L);
        assertThat(created.currentSeason()).isEqualTo(2);
        assertThat(created.currentEpisode()).isEqualTo(5);
        assertThat(created.content()).isNotNull();
        assertThat(created.content().available()).isTrue();
        assertThat(created.content().title()).isEqualTo("Сериал #10");
    }

    @Test
    @DisplayName("Фильм добавляется в дневник без сезона и серии")
    void createMovieEntry() {
        LibraryEntryDto created = libraryService.create(USER_ID,
                new LibraryEntryRequest(MediaType.MOVIE, 3L, WatchStatus.COMPLETED, 1, 1, null));

        assertThat(created.contentType()).isEqualTo(MediaType.MOVIE);
        assertThat(created.contentId()).isEqualTo(3L);
        assertThat(created.currentSeason()).isZero();
        assertThat(created.currentEpisode()).isZero();
        assertThat(created.content().title()).isEqualTo("Фильм #3");
    }

    @Test
    @DisplayName("Повторное добавление того же контента вызывает конфликт")
    void duplicateContentThrows() {
        libraryService.create(USER_ID, series(10L, WatchStatus.PLANNED, 0, 0));

        assertThatThrownBy(() -> libraryService.create(USER_ID, series(10L, WatchStatus.WATCHING, 1, 1)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    @DisplayName("Один и тот же сериал и фильм с одинаковым id не конфликтуют")
    void seriesAndMovieWithSameIdDoNotConflict() {
        libraryService.create(USER_ID, series(7L, WatchStatus.PLANNED, 0, 0));

        LibraryEntryDto movie = libraryService.create(USER_ID,
                new LibraryEntryRequest(MediaType.MOVIE, 7L, WatchStatus.WATCHING, 0, 0, null));

        assertThat(movie.contentType()).isEqualTo(MediaType.MOVIE);
    }

    @Test
    @DisplayName("Сезон больше, чем в каталоге, отклоняется")
    void seasonBeyondCatalogIsRejected() {
        assertThatThrownBy(() -> libraryService.create(USER_ID, series(10L, WatchStatus.WATCHING, 9, 1)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Сезон не может быть больше 3");
    }

    @Test
    @DisplayName("Серия больше, чем в каталоге, отклоняется")
    void episodeBeyondCatalogIsRejected() {
        assertThatThrownBy(() -> libraryService.create(USER_ID, series(10L, WatchStatus.WATCHING, 1, 99)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Серия не может быть больше 30");
    }

    @Test
    @DisplayName("Статус «Завершил» автоматически ставит последний сезон и серию")
    void completedStatusFillsLastSeasonAndEpisode() {
        LibraryEntryDto created = libraryService.create(USER_ID, series(10L, WatchStatus.COMPLETED, 1, 1));

        assertThat(created.currentSeason()).isEqualTo(3);
        assertThat(created.currentEpisode()).isEqualTo(30);
    }

    @Test
    @DisplayName("Обновление прогресса меняет статус, сезон и серию")
    void updateProgress() {
        LibraryEntryDto created = libraryService.create(USER_ID, series(10L, WatchStatus.PLANNED, 0, 0));

        LibraryEntryDto updated = libraryService.updateProgress(USER_ID, created.id(),
                WatchStatus.WATCHING, 3, 7);

        assertThat(updated.status()).isEqualTo(WatchStatus.WATCHING);
        assertThat(updated.currentSeason()).isEqualTo(3);
        assertThat(updated.currentEpisode()).isEqualTo(7);
    }

    @Test
    @DisplayName("Частичное обновление прогресса не сбрасывает остальные поля")
    void partialProgressUpdateKeepsOtherFields() {
        LibraryEntryDto created = libraryService.create(USER_ID, series(10L, WatchStatus.WATCHING, 2, 4));

        LibraryEntryDto updated = libraryService.updateProgress(USER_ID, created.id(), null, null, 9);

        assertThat(updated.currentSeason()).isEqualTo(2);
        assertThat(updated.currentEpisode()).isEqualTo(9);
        assertThat(updated.status()).isEqualTo(WatchStatus.WATCHING);
    }

    @Test
    @DisplayName("Фильтрация дневника по статусу")
    void listFilteredByStatus() {
        libraryService.create(USER_ID, series(1L, WatchStatus.WATCHING, 1, 1));
        libraryService.create(USER_ID, series(2L, WatchStatus.COMPLETED, 1, 10));
        libraryService.create(USER_ID, series(3L, WatchStatus.PLANNED, 0, 0));

        Page<LibraryEntryDto> completed = libraryService.list(USER_ID, WatchStatus.COMPLETED, 0, 20);
        Page<LibraryEntryDto> all = libraryService.list(USER_ID, null, 0, 20);

        assertThat(completed.getTotalElements()).isEqualTo(1);
        assertThat(completed.getContent().get(0).contentId()).isEqualTo(2L);
        assertThat(all.getTotalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("Пагинация дневника работает корректно")
    void listSupportsPagination() {
        for (long i = 1; i <= 5; i++) {
            libraryService.create(USER_ID, series(i, WatchStatus.WATCHING, 1, 1));
        }

        Page<LibraryEntryDto> firstPage = libraryService.list(USER_ID, null, 0, 2);

        assertThat(firstPage.getTotalElements()).isEqualTo(5);
        assertThat(firstPage.getContent()).hasSize(2);
        assertThat(firstPage.getTotalPages()).isEqualTo(3);
    }

    @Test
    @DisplayName("Статистика дневника считает записи по статусам")
    void statsCountsByStatus() {
        libraryService.create(USER_ID, series(1L, WatchStatus.WATCHING, 1, 1));
        libraryService.create(USER_ID, series(2L, WatchStatus.WATCHING, 1, 1));
        libraryService.create(USER_ID, series(3L, WatchStatus.COMPLETED, 1, 10));
        libraryService.create(USER_ID, series(4L, WatchStatus.DROPPED, 1, 2));
        libraryService.create(USER_ID, series(5L, WatchStatus.PLANNED, 0, 0));

        LibraryStatsDto stats = libraryService.stats(USER_ID);

        assertThat(stats.total()).isEqualTo(5);
        assertThat(stats.watching()).isEqualTo(2);
        assertThat(stats.completed()).isEqualTo(1);
        assertThat(stats.dropped()).isEqualTo(1);
        assertThat(stats.planned()).isEqualTo(1);
    }

    @Test
    @DisplayName("Доступ к чужой записи запрещён (не найдена)")
    void otherUserEntryIsNotAccessible() {
        LibraryEntryDto created = libraryService.create(USER_ID, series(10L, WatchStatus.WATCHING, 1, 1));

        assertThatThrownBy(() -> libraryService.getById(999L, created.id()))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("Удаление записи убирает её из дневника")
    void deleteEntry() {
        LibraryEntryDto created = libraryService.create(USER_ID, series(10L, WatchStatus.WATCHING, 1, 1));

        libraryService.delete(USER_ID, created.id());

        assertThat(repository.countByUserId(USER_ID)).isZero();
        assertThatThrownBy(() -> libraryService.getById(USER_ID, created.id()))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("Запись по типу и id контента находится")
    void getByContent() {
        libraryService.create(USER_ID, series(42L, WatchStatus.WATCHING, 2, 3));

        LibraryEntryDto found = libraryService.getByContent(USER_ID, MediaType.SERIES, 42L);

        assertThat(found.contentId()).isEqualTo(42L);
        assertThat(found.contentType()).isEqualTo(MediaType.SERIES);
        assertThat(found.currentSeason()).isEqualTo(2);
    }

    @Test
    @DisplayName("Прогресс и статус сохраняются в БД без изменений")
    void persistedEntityMatchesInput() {
        LibraryEntryDto created = libraryService.create(USER_ID,
                new LibraryEntryRequest(MediaType.SERIES, 10L, WatchStatus.WATCHING, 2, 4, "заметка"));

        LibraryEntry stored = repository.findById(created.id()).orElseThrow();
        assertThat(stored.getCurrentSeason()).isEqualTo(2);
        assertThat(stored.getCurrentEpisode()).isEqualTo(4);
        assertThat(stored.getContentType()).isEqualTo(MediaType.SERIES);
        assertThat(stored.getContentId()).isEqualTo(10L);
        assertThat(stored.getNote()).isEqualTo("заметка");
        assertThat(stored.getUpdatedAt()).isAfterOrEqualTo(Instant.now().minusSeconds(60));
    }
}
