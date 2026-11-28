package com.kinopoisk.catalog.dto;

import java.util.List;

public record MoviePageDto(
        List<MovieDto> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last) {
}
