package com.kinopoisk.catalog.web;

import com.kinopoisk.catalog.dto.ContentPageDto;
import com.kinopoisk.catalog.dto.FilterOptionsDto;
import com.kinopoisk.catalog.service.CatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/catalog")
@Tag(name = "Единый каталог", description = "Общий список фильмов и сериалов: поиск, фильтры, пагинация")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    @Operation(summary = "Поиск по каталогу с выбором типа: все, сериалы или фильмы")
    public ResponseEntity<ContentPageDto> search(
            @RequestParam(defaultValue = "ALL") String type,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer yearFrom,
            @RequestParam(required = false) Integer yearTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String sort) {
        return ResponseEntity.ok(
                catalogService.search(type, q, genre, country, status, yearFrom, yearTo, page, size, sort));
    }

    @GetMapping("/filters")
    @Operation(summary = "Доступные значения фильтров для выбранного типа контента")
    public ResponseEntity<FilterOptionsDto> filters(@RequestParam(defaultValue = "ALL") String type) {
        return ResponseEntity.ok(catalogService.getFilterOptions(type));
    }
}
