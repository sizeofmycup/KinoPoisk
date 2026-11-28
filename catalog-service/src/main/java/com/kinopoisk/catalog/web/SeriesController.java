package com.kinopoisk.catalog.web;

import com.kinopoisk.catalog.dto.FilterOptionsDto;
import com.kinopoisk.catalog.dto.SeriesCreateRequest;
import com.kinopoisk.catalog.dto.SeriesDto;
import com.kinopoisk.catalog.dto.SeriesPageDto;
import com.kinopoisk.catalog.dto.SeriesUpdateRequest;
import com.kinopoisk.catalog.service.SeriesService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/series")
@Tag(name = "Каталог сериалов", description = "Поиск, фильтрация и пагинация каталога")
public class SeriesController {

    private final SeriesService seriesService;
    private final AdminGuard adminGuard;

    public SeriesController(SeriesService seriesService, AdminGuard adminGuard) {
        this.seriesService = seriesService;
        this.adminGuard = adminGuard;
    }

    @PostMapping
    @Operation(summary = "Создать сериал (только ADMIN)")
    public ResponseEntity<SeriesDto> create(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @Valid @RequestBody SeriesCreateRequest request) {
        adminGuard.requireAdmin(role);
        return ResponseEntity.status(HttpStatus.CREATED).body(seriesService.create(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Обновить сериал (только ADMIN)")
    public ResponseEntity<SeriesDto> update(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @PathVariable Long id,
            @Valid @RequestBody SeriesUpdateRequest request) {
        adminGuard.requireAdmin(role);
        return ResponseEntity.ok(seriesService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить сериал (только ADMIN)")
    public ResponseEntity<Void> delete(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @PathVariable Long id) {
        adminGuard.requireAdmin(role);
        seriesService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    @Operation(summary = "Поиск сериалов с фильтрами и пагинацией")
    public ResponseEntity<SeriesPageDto> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer yearFrom,
            @RequestParam(required = false) Integer yearTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String sort) {
        return ResponseEntity.ok(seriesService.search(q, genre, country, status, yearFrom, yearTo, page, size, sort));
    }

    @GetMapping("/filters")
    @Operation(summary = "Доступные значения фильтров (жанры, страны, статусы, годы)")
    public ResponseEntity<FilterOptionsDto> filters() {
        return ResponseEntity.ok(seriesService.getFilterOptions());
    }

    @GetMapping("/batch")
    @Operation(summary = "Получить несколько сериалов по списку id (используется другими сервисами)")
    public ResponseEntity<List<SeriesDto>> batch(@RequestParam List<Long> ids) {
        return ResponseEntity.ok(seriesService.getByIds(ids));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Карточка сериала по id")
    public ResponseEntity<SeriesDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(seriesService.getById(id));
    }
}
