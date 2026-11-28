package com.kinopoisk.catalog.dto;

import com.kinopoisk.catalog.domain.Movie;

import java.util.Set;
import java.util.TreeSet;

public record MovieDto(
        Long id,
        String title,
        String originalTitle,
        String description,
        Integer releaseYear,
        String country,
        String status,
        Integer durationMinutes,
        Set<String> genres,
        String posterVersion) {

    public static MovieDto from(Movie movie) {
        return new MovieDto(
                movie.getId(),
                movie.getTitle(),
                movie.getOriginalTitle(),
                movie.getDescription(),
                movie.getReleaseYear(),
                movie.getCountry(),
                movie.getStatus(),
                movie.getDurationMinutes(),
                movie.getGenres() == null ? Set.of() : new TreeSet<>(movie.getGenres()),
                movie.getPosterFile());
    }
}
