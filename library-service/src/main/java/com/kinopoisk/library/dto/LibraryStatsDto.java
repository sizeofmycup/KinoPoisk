package com.kinopoisk.library.dto;

public record LibraryStatsDto(
        long total,
        long watching,
        long completed,
        long dropped,
        long planned) {
}
