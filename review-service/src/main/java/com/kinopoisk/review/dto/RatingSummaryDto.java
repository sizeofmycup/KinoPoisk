package com.kinopoisk.review.dto;

public record RatingSummaryDto(
        Long contentId,
        double averageRating,
        long reviewsCount) {

    public static RatingSummaryDto empty(Long contentId) {
        return new RatingSummaryDto(contentId, 0.0, 0);
    }
}
