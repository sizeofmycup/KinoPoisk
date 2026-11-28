package com.kinopoisk.catalog.dto;

import java.util.Set;

/**
 * Единая карточка каталога: сериал или фильм.
 */
public record ContentCardDto(
        String mediaType,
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
        Integer durationMinutes,
        Set<String> genres,
        String posterVersion) {
}
