package com.kinopoisk.catalog.dto;

import java.util.List;

public record FilterOptionsDto(
        List<String> genres,
        List<String> countries,
        List<String> statuses,
        List<Integer> years) {
}
