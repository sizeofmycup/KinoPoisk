package com.kinopoisk.review.service;

import com.kinopoisk.review.domain.MediaType;
import com.kinopoisk.review.domain.Review;
import com.kinopoisk.review.dto.RatingSummaryDto;
import com.kinopoisk.review.dto.ReviewDto;
import com.kinopoisk.review.dto.ReviewRequest;
import com.kinopoisk.review.exception.ConflictException;
import com.kinopoisk.review.exception.NotFoundException;
import com.kinopoisk.review.repository.ReviewRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);

    private static final int MAX_PAGE_SIZE = 100;

    private final ReviewRepository repository;

    public ReviewService(ReviewRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public ReviewDto create(Long userId, ReviewRequest request) {
        if (repository.existsByUserIdAndMediaTypeAndContentId(userId, request.mediaType(), request.contentId())) {
            throw new ConflictException("Отзыв на этот контент уже существует: "
                    + request.mediaType() + " id=" + request.contentId());
        }

        Instant now = Instant.now();
        Review review = Review.builder()
                .userId(userId)
                .mediaType(request.mediaType())
                .contentId(request.contentId())
                .rating(request.rating())
                .text(request.text())
                .createdAt(now)
                .updatedAt(now)
                .build();

        Review saved = repository.save(review);
        log.info("Создан отзыв id={} userId={} content={} id={} rating={}",
                saved.getId(), userId, saved.getMediaType(), saved.getContentId(), saved.getRating());
        return ReviewDto.from(saved);
    }

    @Transactional
    public ReviewDto update(Long userId, Long reviewId, ReviewRequest request) {
        Review review = findOwned(userId, reviewId);

        boolean contentChanged = review.getMediaType() != request.mediaType()
                || !review.getContentId().equals(request.contentId());
        if (contentChanged
                && repository.existsByUserIdAndMediaTypeAndContentId(userId, request.mediaType(), request.contentId())) {
            throw new ConflictException("Отзыв на этот контент уже существует: "
                    + request.mediaType() + " id=" + request.contentId());
        }

        review.setMediaType(request.mediaType());
        review.setContentId(request.contentId());
        review.setRating(request.rating());
        review.setText(request.text());
        review.setUpdatedAt(Instant.now());

        Review saved = repository.save(review);
        log.info("Обновлён отзыв id={} userId={} rating={}", saved.getId(), userId, saved.getRating());
        return ReviewDto.from(saved);
    }

    @Transactional
    public ReviewDto upsert(Long userId, ReviewRequest request) {
        return repository.findByUserIdAndMediaTypeAndContentId(userId, request.mediaType(), request.contentId())
                .map(existing -> update(userId, existing.getId(), request))
                .orElseGet(() -> create(userId, request));
    }

    @Transactional
    public void delete(Long userId, Long reviewId) {
        Review review = findOwned(userId, reviewId);
        repository.delete(review);
        log.info("Удалён отзыв id={} userId={}", reviewId, userId);
    }

    @Transactional(readOnly = true)
    public ReviewDto getById(Long userId, Long reviewId) {
        return ReviewDto.from(findOwned(userId, reviewId));
    }

    @Transactional(readOnly = true)
    public ReviewDto getByContent(Long userId, MediaType mediaType, Long contentId) {
        Review review = repository.findByUserIdAndMediaTypeAndContentId(userId, mediaType, contentId)
                .orElseThrow(() -> new NotFoundException(
                        "Отзыв не найден: " + mediaType + " id=" + contentId));
        return ReviewDto.from(review);
    }

    @Transactional(readOnly = true)
    public Page<ReviewDto> listByContent(MediaType mediaType, Long contentId, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return repository.findByMediaTypeAndContentId(mediaType, contentId, pageable).map(ReviewDto::from);
    }

    @Transactional(readOnly = true)
    public Page<ReviewDto> listByUser(Long userId, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return repository.findByUserId(userId, pageable).map(ReviewDto::from);
    }

    @Transactional(readOnly = true)
    public RatingSummaryDto ratingSummary(MediaType mediaType, Long contentId) {
        Double average = repository.averageRating(mediaType, contentId);
        long count = repository.countByMediaTypeAndContentId(mediaType, contentId);
        return new RatingSummaryDto(contentId, round(average), count);
    }

    @Transactional(readOnly = true)
    public Map<Long, RatingSummaryDto> ratingsFor(MediaType mediaType, List<Long> contentIds) {
        if (contentIds == null || contentIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, RatingSummaryDto> result = new HashMap<>();
        for (Object[] row : repository.aggregateForContentIds(mediaType, contentIds)) {
            Long contentId = (Long) row[0];
            double average = row[1] == null ? 0.0 : ((Number) row[1]).doubleValue();
            long count = ((Number) row[2]).longValue();
            result.put(contentId, new RatingSummaryDto(contentId, round(average), count));
        }

        for (Long contentId : contentIds) {
            result.computeIfAbsent(contentId, RatingSummaryDto::empty);
        }
        return result;
    }

    private Review findOwned(Long userId, Long reviewId) {
        Review review = repository.findById(reviewId)
                .orElseThrow(() -> new NotFoundException("Отзыв не найден: id=" + reviewId));
        if (!review.getUserId().equals(userId)) {
            throw new NotFoundException("Отзыв не найден: id=" + reviewId);
        }
        return review;
    }

    private double round(Double value) {
        if (value == null) {
            return 0.0;
        }
        return Math.round(value * 100.0) / 100.0;
    }
}
