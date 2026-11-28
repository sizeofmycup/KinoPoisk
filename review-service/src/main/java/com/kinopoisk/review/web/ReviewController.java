package com.kinopoisk.review.web;

import com.kinopoisk.review.domain.MediaType;
import com.kinopoisk.review.dto.RatingSummaryDto;
import com.kinopoisk.review.dto.ReviewDto;
import com.kinopoisk.review.dto.ReviewRequest;
import com.kinopoisk.review.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reviews")
@Tag(name = "Отзывы", description = "Отзывы и оценки для сериалов и фильмов")
@SecurityRequirement(name = "bearerAuth")
public class ReviewController {

    private static final String USER_ID_HEADER = "X-User-Id";

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/content/{mediaType}/{contentId}")
    @Operation(summary = "Отзывы по конкретному сериалу или фильму")
    public ResponseEntity<Page<ReviewDto>> listByContent(
            @Parameter(description = "Тип контента: SERIES или MOVIE") @PathVariable MediaType mediaType,
            @PathVariable Long contentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(reviewService.listByContent(mediaType, contentId, page, size));
    }

    @GetMapping("/content/{mediaType}/{contentId}/rating")
    @Operation(summary = "Средняя оценка и количество отзывов")
    public ResponseEntity<RatingSummaryDto> rating(
            @PathVariable MediaType mediaType,
            @PathVariable Long contentId) {
        return ResponseEntity.ok(reviewService.ratingSummary(mediaType, contentId));
    }

    @GetMapping("/ratings")
    @Operation(summary = "Средние оценки сразу по списку id (для карточек каталога)")
    public ResponseEntity<Map<Long, RatingSummaryDto>> ratings(
            @RequestParam(defaultValue = "SERIES") MediaType mediaType,
            @RequestParam(name = "ids") List<Long> ids) {
        return ResponseEntity.ok(reviewService.ratingsFor(mediaType, ids));
    }

    @GetMapping("/me")
    @Operation(summary = "Отзывы текущего пользователя")
    public ResponseEntity<Page<ReviewDto>> listMine(
            @RequestHeader(USER_ID_HEADER) Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(reviewService.listByUser(userId, page, size));
    }

    @GetMapping("/me/content/{mediaType}/{contentId}")
    @Operation(summary = "Отзыв текущего пользователя по конкретному контенту")
    public ResponseEntity<ReviewDto> myReview(
            @RequestHeader(USER_ID_HEADER) Long userId,
            @PathVariable MediaType mediaType,
            @PathVariable Long contentId) {
        return ResponseEntity.ok(reviewService.getByContent(userId, mediaType, contentId));
    }

    @GetMapping("/{reviewId}")
    @Operation(summary = "Отзыв по id")
    public ResponseEntity<ReviewDto> getById(@RequestHeader(USER_ID_HEADER) Long userId,
                                             @PathVariable Long reviewId) {
        return ResponseEntity.ok(reviewService.getById(userId, reviewId));
    }

    @PostMapping
    @Operation(summary = "Создать отзыв")
    public ResponseEntity<ReviewDto> create(@RequestHeader(USER_ID_HEADER) Long userId,
                                            @Valid @RequestBody ReviewRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewService.create(userId, request));
    }

    @PostMapping("/upsert")
    @Operation(summary = "Создать или обновить отзыв пользователя на контент")
    public ResponseEntity<ReviewDto> upsert(@RequestHeader(USER_ID_HEADER) Long userId,
                                            @Valid @RequestBody ReviewRequest request) {
        return ResponseEntity.ok(reviewService.upsert(userId, request));
    }

    @PutMapping("/{reviewId}")
    @Operation(summary = "Обновить отзыв")
    public ResponseEntity<ReviewDto> update(@RequestHeader(USER_ID_HEADER) Long userId,
                                            @PathVariable Long reviewId,
                                            @Valid @RequestBody ReviewRequest request) {
        return ResponseEntity.ok(reviewService.update(userId, reviewId, request));
    }

    @DeleteMapping("/{reviewId}")
    @Operation(summary = "Удалить отзыв")
    public ResponseEntity<Void> delete(@RequestHeader(USER_ID_HEADER) Long userId,
                                       @PathVariable Long reviewId) {
        reviewService.delete(userId, reviewId);
        return ResponseEntity.noContent().build();
    }
}
