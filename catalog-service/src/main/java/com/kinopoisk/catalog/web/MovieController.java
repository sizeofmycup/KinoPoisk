package com.kinopoisk.catalog.web;

import com.kinopoisk.catalog.dto.FilterOptionsDto;
import com.kinopoisk.catalog.dto.MovieCreateRequest;
import com.kinopoisk.catalog.dto.MovieDto;
import com.kinopoisk.catalog.dto.MoviePageDto;
import com.kinopoisk.catalog.dto.MovieUpdateRequest;
import com.kinopoisk.catalog.service.MovieService;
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
@RequestMapping("/api/movies")
@Tag(name = "Каталог фильмов", description = "Поиск, фильтрация и пагинация каталога фильмов")
public class MovieController {

    private final MovieService movieService;
    private final AdminGuard adminGuard;

    public MovieController(MovieService movieService, AdminGuard adminGuard) {
        this.movieService = movieService;
        this.adminGuard = adminGuard;
    }

    @PostMapping
    @Operation(summary = "Создать фильм (только ADMIN)")
    public ResponseEntity<MovieDto> create(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @Valid @RequestBody MovieCreateRequest request) {
        adminGuard.requireAdmin(role);
        return ResponseEntity.status(HttpStatus.CREATED).body(movieService.create(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Обновить фильм (только ADMIN)")
    public ResponseEntity<MovieDto> update(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @PathVariable Long id,
            @Valid @RequestBody MovieUpdateRequest request) {
        adminGuard.requireAdmin(role);
        return ResponseEntity.ok(movieService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить фильм (только ADMIN)")
    public ResponseEntity<Void> delete(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @PathVariable Long id) {
        adminGuard.requireAdmin(role);
        movieService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    @Operation(summary = "Поиск фильмов с фильтрами и пагинацией")
    public ResponseEntity<MoviePageDto> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer yearFrom,
            @RequestParam(required = false) Integer yearTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String sort) {
        return ResponseEntity.ok(movieService.search(q, genre, country, status, yearFrom, yearTo, page, size, sort));
    }

    @GetMapping("/filters")
    @Operation(summary = "Доступные значения фильтров (жанры, страны, статусы, годы)")
    public ResponseEntity<FilterOptionsDto> filters() {
        return ResponseEntity.ok(movieService.getFilterOptions());
    }

    @GetMapping("/batch")
    @Operation(summary = "Получить несколько фильмов по списку id (используется другими сервисами)")
    public ResponseEntity<List<MovieDto>> batch(@RequestParam List<Long> ids) {
        return ResponseEntity.ok(movieService.getByIds(ids));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Карточка фильма по id")
    public ResponseEntity<MovieDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(movieService.getById(id));
    }
}
