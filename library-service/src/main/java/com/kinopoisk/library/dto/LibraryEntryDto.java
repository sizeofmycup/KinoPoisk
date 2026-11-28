package com.kinopoisk.library.dto;

import com.kinopoisk.library.domain.LibraryEntry;
import com.kinopoisk.library.domain.MediaType;
import com.kinopoisk.library.domain.WatchStatus;

import java.time.Instant;

public record LibraryEntryDto(
        Long id,
        Long userId,
        Long contentId,
        MediaType contentType,
        WatchStatus status,
        Integer currentSeason,
        Integer currentEpisode,
        String note,
        Instant createdAt,
        Instant updatedAt,
        ContentSummaryDto content) {

    public static LibraryEntryDto from(LibraryEntry entry, ContentSummaryDto content) {
        return new LibraryEntryDto(
                entry.getId(),
                entry.getUserId(),
                entry.getContentId(),
                entry.getContentType(),
                entry.getStatus(),
                entry.getCurrentSeason(),
                entry.getCurrentEpisode(),
                entry.getNote(),
                entry.getCreatedAt(),
                entry.getUpdatedAt(),
                content);
    }
}
