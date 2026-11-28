package com.kinopoisk.frontend.dto;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public class LibraryEntryView {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());

    private Long id;
    private Long userId;
    private Long contentId;
    private String contentType;
    private String status;
    private Integer currentSeason;
    private Integer currentEpisode;
    private String note;
    private Instant createdAt;
    private Instant updatedAt;
    private ContentSummaryView content;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getContentId() {
        return contentId;
    }

    public void setContentId(Long contentId) {
        this.contentId = contentId;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getCurrentSeason() {
        return currentSeason;
    }

    public void setCurrentSeason(Integer currentSeason) {
        this.currentSeason = currentSeason;
    }

    public Integer getCurrentEpisode() {
        return currentEpisode;
    }

    public void setCurrentEpisode(Integer currentEpisode) {
        this.currentEpisode = currentEpisode;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public ContentSummaryView getContent() {
        return content;
    }

    public void setContent(ContentSummaryView content) {
        this.content = content;
    }

    public boolean isMovie() {
        return ContentCardView.MOVIE.equals(contentType);
    }

    public String getTypeLabel() {
        return isMovie() ? "Фильм" : "Сериал";
    }

    public String getUrl() {
        return isMovie() ? "/movies/" + contentId : "/series/" + contentId;
    }

    public String getPosterUrl() {
        return "/poster/" + (isMovie() ? "movie" : "series") + "/" + contentId
                + "?v=" + ContentCardView.POSTER_VERSION;
    }

    public String getProgressLabel() {
        if (isMovie()) {
            return "—";
        }
        int season = currentSeason == null ? 0 : currentSeason;
        int episode = currentEpisode == null ? 0 : currentEpisode;
        if (season == 0 && episode == 0) {
            return "не начат";
        }
        return "S" + season + " E" + episode;
    }

    public String getStatusLabel() {
        return StatusLabels.label(status);
    }

    public String getTitle() {
        if (content != null && content.getTitle() != null) {
            return content.getTitle();
        }
        return getTypeLabel() + " #" + contentId;
    }

    public String getUpdatedLabel() {
        return updatedAt == null ? "—" : FORMATTER.format(updatedAt);
    }
}
