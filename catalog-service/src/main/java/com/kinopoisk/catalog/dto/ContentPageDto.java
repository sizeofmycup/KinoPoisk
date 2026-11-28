package com.kinopoisk.catalog.dto;

import java.util.List;

/**
 * Страница единого каталога фильмов и сериалов.
 */
public record ContentPageDto(
        List<ContentCardDto> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last) {
}
