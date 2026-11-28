package com.kinopoisk.library.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Set;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ContentSummaryDto(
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
        Boolean available) {

    public ContentSummaryDto {
        if (available == null) {
            available = title != null;
        }
    }

    public static ContentSummaryDto unavailable(Long id) {
        return new ContentSummaryDto(id, "Недоступно (catalog-service offline)", null, null,
                null, null, null, null, null, null, null, null, Set.of(), false);
    }
}
