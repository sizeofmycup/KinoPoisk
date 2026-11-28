package com.kinopoisk.review.dto;

import com.kinopoisk.review.domain.MediaType;
import com.kinopoisk.review.domain.Review;

import java.time.Instant;

public record ReviewDto(
        Long id,
        Long userId,
        MediaType mediaType,
        Long contentId,
        Integer rating,
        String text,
        Instant createdAt,
        Instant updatedAt) {

    public static ReviewDto from(Review review) {
        return new ReviewDto(
                review.getId(),
                review.getUserId(),
                review.getMediaType(),
                review.getContentId(),
                review.getRating(),
                review.getText(),
                review.getCreatedAt(),
                review.getUpdatedAt());
    }
}
