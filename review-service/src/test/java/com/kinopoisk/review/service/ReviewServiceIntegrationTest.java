package com.kinopoisk.review.service;

import com.kinopoisk.review.domain.MediaType;
import com.kinopoisk.review.dto.RatingSummaryDto;
import com.kinopoisk.review.dto.ReviewDto;
import com.kinopoisk.review.dto.ReviewRequest;
import com.kinopoisk.review.exception.ConflictException;
import com.kinopoisk.review.exception.NotFoundException;
import com.kinopoisk.review.repository.ReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class ReviewServiceIntegrationTest {

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private ReviewRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private ReviewRequest series(Long contentId, int rating, String text) {
        return new ReviewRequest(MediaType.SERIES, contentId, rating, text);
    }

    private ReviewRequest movie(Long contentId, int rating, String text) {
        return new ReviewRequest(MediaType.MOVIE, contentId, rating, text);
    }

    @Test
    @DisplayName("Создание отзыва сохраняет оценку и текст")
    void createReview() {
        ReviewDto review = reviewService.create(1L, series(100L, 9, "Отличный сериал"));

        assertThat(review.id()).isNotNull();
        assertThat(review.rating()).isEqualTo(9);
        assertThat(review.text()).isEqualTo("Отличный сериал");
        assertThat(review.contentId()).isEqualTo(100L);
        assertThat(review.mediaType()).isEqualTo(MediaType.SERIES);
    }

    @Test
    @DisplayName("Повторный отзыв того же пользователя на контент вызывает конфликт")
    void duplicateReviewThrows() {
        reviewService.create(1L, series(100L, 9, "Первый"));
        repository.flush();

        assertThatThrownBy(() -> reviewService.create(1L, series(100L, 5, "Второй")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    @DisplayName("На сериал и фильм с одинаковым id можно оставить разные отзывы")
    void seriesAndMovieWithSameIdAreIndependent() {
        reviewService.create(1L, series(10L, 9, "Сериал"));
        reviewService.create(1L, movie(10L, 6, "Фильм"));

        assertThat(repository.count()).isEqualTo(2);
        assertThat(reviewService.getByContent(1L, MediaType.SERIES, 10L).text()).isEqualTo("Сериал");
        assertThat(reviewService.getByContent(1L, MediaType.MOVIE, 10L).text()).isEqualTo("Фильм");
    }

    @Test
    @DisplayName("Средняя оценка считается верно и округляется")
    void averageRatingIsCalculated() {
        reviewService.create(1L, series(100L, 10, null));
        reviewService.create(2L, series(100L, 7, null));
        reviewService.create(3L, series(100L, 6, null));
        repository.flush();

        RatingSummaryDto summary = reviewService.ratingSummary(MediaType.SERIES, 100L);

        assertThat(summary.reviewsCount()).isEqualTo(3);
        assertThat(summary.averageRating()).isEqualTo(7.67);
    }

    @Test
    @DisplayName("Средняя оценка округляется до двух знаков")
    void averageRatingRounding() {
        reviewService.create(1L, series(100L, 8, null));
        reviewService.create(2L, series(100L, 9, null));
        repository.flush();

        RatingSummaryDto summary = reviewService.ratingSummary(MediaType.SERIES, 100L);

        assertThat(summary.averageRating()).isEqualTo(8.5);
    }

    @Test
    @DisplayName("Сводка для контента без отзывов возвращает 0")
    void ratingSummaryForContentWithoutReviews() {
        RatingSummaryDto summary = reviewService.ratingSummary(MediaType.MOVIE, 999L);

        assertThat(summary.averageRating()).isZero();
        assertThat(summary.reviewsCount()).isZero();
    }

    @Test
    @DisplayName("Пакетная сводка оценок возвращает данные по всем запрошенным id")
    void batchRatings() {
        reviewService.create(1L, series(1L, 10, null));
        reviewService.create(2L, series(1L, 8, null));
        reviewService.create(1L, series(2L, 6, null));
        repository.flush();

        Map<Long, RatingSummaryDto> ratings = reviewService.ratingsFor(MediaType.SERIES, List.of(1L, 2L, 3L));

        assertThat(ratings.get(1L).averageRating()).isEqualTo(9.0);
        assertThat(ratings.get(1L).reviewsCount()).isEqualTo(2);
        assertThat(ratings.get(2L).averageRating()).isEqualTo(6.0);
        assertThat(ratings.get(3L).reviewsCount()).isZero();
    }

    @Test
    @DisplayName("Обновление отзыва меняет оценку и текст")
    void updateReview() {
        ReviewDto created = reviewService.create(1L, series(100L, 5, "Так себе"));

        ReviewDto updated = reviewService.update(1L, created.id(), series(100L, 8, "Пересмотрел — хорошо"));

        assertThat(updated.rating()).isEqualTo(8);
        assertThat(updated.text()).isEqualTo("Пересмотрел — хорошо");
    }

    @Test
    @DisplayName("Upsert создаёт отзыв, если его нет, и обновляет существующий")
    void upsertCreatesThenUpdates() {
        ReviewDto created = reviewService.upsert(1L, series(100L, 4, "Раз"));
        ReviewDto updated = reviewService.upsert(1L, series(100L, 9, "Два"));

        assertThat(updated.id()).isEqualTo(created.id());
        assertThat(updated.rating()).isEqualTo(9);
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Чужой отзыв недоступен для чтения и изменения")
    void otherUserReviewIsNotAccessible() {
        ReviewDto created = reviewService.create(1L, series(100L, 9, "Мой"));

        assertThatThrownBy(() -> reviewService.getById(2L, created.id()))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> reviewService.delete(2L, created.id()))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("Список отзывов на контент поддерживает пагинацию")
    void listByContentWithPagination() {
        for (long i = 1; i <= 5; i++) {
            reviewService.create(i, series(100L, (int) i, "Отзыв " + i));
        }
        repository.flush();

        Page<ReviewDto> firstPage = reviewService.listByContent(MediaType.SERIES, 100L, 0, 2);

        assertThat(firstPage.getTotalElements()).isEqualTo(5);
        assertThat(firstPage.getContent()).hasSize(2);
        assertThat(firstPage.getTotalPages()).isEqualTo(3);
    }

    @Test
    @DisplayName("Список отзывов пользователя отдаёт только его отзывы")
    void listByUserReturnsOwnReviews() {
        reviewService.create(7L, series(55L, 10, "Супер"));
        reviewService.create(8L, series(55L, 1, "Не моё"));
        repository.flush();

        Page<ReviewDto> page = reviewService.listByUser(7L, 0, 10);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).userId()).isEqualTo(7L);
    }

    @Test
    @DisplayName("Удаление отзыва убирает его из базы")
    void deleteReview() {
        ReviewDto created = reviewService.create(1L, series(100L, 9, null));

        reviewService.delete(1L, created.id());

        assertThat(repository.count()).isZero();
    }

    @Test
    @DisplayName("Отзыв по типу и id контента для конкретного пользователя")
    void getByContentForUser() {
        reviewService.create(7L, series(55L, 10, "Супер"));

        ReviewDto review = reviewService.getByContent(7L, MediaType.SERIES, 55L);

        assertThat(review.rating()).isEqualTo(10);
        assertThat(review.userId()).isEqualTo(7L);
    }
}
