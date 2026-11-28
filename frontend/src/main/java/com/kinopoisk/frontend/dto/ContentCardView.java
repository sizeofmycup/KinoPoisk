package com.kinopoisk.frontend.dto;

import java.util.List;
import java.util.Set;

/**
 * Единое представление элемента каталога: сериала или фильма.
 */
public class ContentCardView {

    public static final String ALL = "ALL";
    public static final String SERIES = "SERIES";
    public static final String MOVIE = "MOVIE";

    /** Версия генератора обложек: меняет URL, чтобы браузер не показывал старый кэш. */
    public static final String POSTER_VERSION = "2";

    private Long id;
    private String mediaType;
    private String title;
    private String originalTitle;
    private String description;
    private Integer releaseYear;
    private Integer endYear;
    private String country;
    private String status;
    private Integer seasonsCount;
    private Integer episodesCount;
    private Integer episodeDuration;
    private Integer durationMinutes;
    private Set<String> genres;

    /** Имя файла загруженной обложки: используется как версия URL, чтобы сбросить кэш. */
    private String posterVersion;

    private RatingView rating;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getMediaType() {
        return mediaType;
    }

    public void setMediaType(String mediaType) {
        this.mediaType = mediaType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getOriginalTitle() {
        return originalTitle;
    }

    public void setOriginalTitle(String originalTitle) {
        this.originalTitle = originalTitle;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getReleaseYear() {
        return releaseYear;
    }

    public void setReleaseYear(Integer releaseYear) {
        this.releaseYear = releaseYear;
    }

    public Integer getEndYear() {
        return endYear;
    }

    public void setEndYear(Integer endYear) {
        this.endYear = endYear;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getSeasonsCount() {
        return seasonsCount;
    }

    public void setSeasonsCount(Integer seasonsCount) {
        this.seasonsCount = seasonsCount;
    }

    public Integer getEpisodesCount() {
        return episodesCount;
    }

    public void setEpisodesCount(Integer episodesCount) {
        this.episodesCount = episodesCount;
    }

    public Integer getEpisodeDuration() {
        return episodeDuration;
    }

    public void setEpisodeDuration(Integer episodeDuration) {
        this.episodeDuration = episodeDuration;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public Set<String> getGenres() {
        return genres;
    }

    public void setGenres(Set<String> genres) {
        this.genres = genres;
    }

    public String getPosterVersion() {
        return posterVersion;
    }

    public void setPosterVersion(String posterVersion) {
        this.posterVersion = posterVersion;
    }

    public RatingView getRating() {
        return rating;
    }

    public void setRating(RatingView rating) {
        this.rating = rating;
    }

    public boolean isMovie() {
        return MOVIE.equals(mediaType);
    }

    public String getTypeLabel() {
        return isMovie() ? "Фильм" : "Сериал";
    }

    public String getUrl() {
        return isMovie() ? "/movies/" + id : "/series/" + id;
    }

    public String getPosterUrl() {
        String version = posterVersion == null || posterVersion.isBlank() ? POSTER_VERSION : posterVersion;
        return "/poster/" + (isMovie() ? "movie" : "series") + "/" + id + "?v=" + version;
    }

    public String getYearsLabel() {
        if (releaseYear == null) {
            return "—";
        }
        if (endYear == null || endYear.equals(releaseYear)) {
            return String.valueOf(releaseYear);
        }
        return releaseYear + "–" + endYear;
    }

    public List<String> getGenreList() {
        return genres == null ? List.of() : genres.stream().sorted().toList();
    }

    public String getMetaLabel() {
        if (isMovie()) {
            return durationMinutes == null ? "" : durationMinutes + " мин";
        }
        if (seasonsCount == null) {
            return "";
        }
        StringBuilder meta = new StringBuilder(seasonsCount + " " + plural(seasonsCount, "сезон", "сезона", "сезонов"));
        if (episodesCount != null) {
            meta.append(" · ").append(episodesCount).append(" ").append(plural(episodesCount, "серия", "серии", "серий"));
        }
        return meta.toString();
    }

    public String getProgressLimitLabel() {
        if (isMovie()) {
            return "";
        }
        if (seasonsCount == null && episodesCount == null) {
            return "";
        }
        return "в каталоге: "
                + (seasonsCount == null ? "—" : seasonsCount) + " сез., "
                + (episodesCount == null ? "—" : episodesCount) + " сер.";
    }

    private static String plural(int number, String one, String few, String many) {
        int mod100 = number % 100;
        if (mod100 >= 11 && mod100 <= 14) {
            return many;
        }
        int mod10 = number % 10;
        if (mod10 == 1) {
            return one;
        }
        if (mod10 >= 2 && mod10 <= 4) {
            return few;
        }
        return many;
    }
}
