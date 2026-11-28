package com.kinopoisk.frontend.dto;

public class RatingView {

    private Long contentId;
    private double averageRating;
    private long reviewsCount;

    public Long getContentId() {
        return contentId;
    }

    public void setContentId(Long contentId) {
        this.contentId = contentId;
    }

    public double getAverageRating() {
        return averageRating;
    }

    public void setAverageRating(double averageRating) {
        this.averageRating = averageRating;
    }

    public long getReviewsCount() {
        return reviewsCount;
    }

    public void setReviewsCount(long reviewsCount) {
        this.reviewsCount = reviewsCount;
    }

    public String getDisplay() {
        if (reviewsCount == 0) {
            return "—";
        }
        return String.format("%.2f", averageRating);
    }
}
