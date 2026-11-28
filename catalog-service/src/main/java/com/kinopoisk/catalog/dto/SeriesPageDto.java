package com.kinopoisk.catalog.dto;

import java.util.List;

public record SeriesPageDto(
        List<SeriesDto> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last) {
}
