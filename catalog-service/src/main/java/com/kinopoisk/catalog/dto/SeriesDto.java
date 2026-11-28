package com.kinopoisk.catalog.dto;

import com.kinopoisk.catalog.domain.Series;

import java.util.Set;
import java.util.TreeSet;

public record SeriesDto(
        Long id,
        String title,
        String originalTitle,
        String description,
        Integer releaseYear,
        Integer endYear,
        String country,
        String status,
        Integer seasonsCount,
        Integer episodesCount,
        Integer episodeDuration,
        Set<String> genres,
        String posterVersion) {

    public static SeriesDto from(Series series) {
        return new SeriesDto(
                series.getId(),
                series.getTitle(),
                series.getOriginalTitle(),
                series.getDescription(),
                series.getReleaseYear(),
                series.getEndYear(),
                series.getCountry(),
                series.getStatus(),
                series.getSeasonsCount(),
                series.getEpisodesCount(),
                series.getEpisodeDuration(),
                series.getGenres() == null ? Set.of() : new TreeSet<>(series.getGenres()),
                series.getPosterFile());
    }
}
