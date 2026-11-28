package com.kinopoisk.library.web;

import com.kinopoisk.library.domain.MediaType;
import com.kinopoisk.library.domain.WatchStatus;
import com.kinopoisk.library.dto.LibraryEntryDto;
import com.kinopoisk.library.dto.LibraryEntryRequest;
import com.kinopoisk.library.dto.LibraryStatsDto;
import com.kinopoisk.library.service.LibraryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/library")
@Tag(name = "Дневник просмотра", description = "Личные записи: статус и прогресс просмотра сериалов и фильмов")
@SecurityRequirement(name = "bearerAuth")
public class LibraryController {

    private static final String USER_ID_HEADER = "X-User-Id";

    private final LibraryService libraryService;

    public LibraryController(LibraryService libraryService) {
        this.libraryService = libraryService;
    }

    @GetMapping
    @Operation(summary = "Список записей дневника с пагинацией и фильтром по статусу")
    public ResponseEntity<Page<LibraryEntryDto>> list(
            @RequestHeader(USER_ID_HEADER) Long userId,
            @Parameter(description = "Фильтр по статусу просмотра") @RequestParam(required = false) WatchStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(libraryService.list(userId, status, page, size));
    }

    @GetMapping("/stats")
    @Operation(summary = "Сводная статистика дневника пользователя")
    public ResponseEntity<LibraryStatsDto> stats(@RequestHeader(USER_ID_HEADER) Long userId) {
        return ResponseEntity.ok(libraryService.stats(userId));
    }

    @GetMapping("/{entryId}")
    @Operation(summary = "Одна запись дневника по id")
    public ResponseEntity<LibraryEntryDto> getById(@RequestHeader(USER_ID_HEADER) Long userId,
                                                   @PathVariable Long entryId) {
        return ResponseEntity.ok(libraryService.getById(userId, entryId));
    }

    @GetMapping("/by-content/{contentType}/{contentId}")
    @Operation(summary = "Запись дневника по типу контента и id")
    public ResponseEntity<LibraryEntryDto> getByContent(@RequestHeader(USER_ID_HEADER) Long userId,
                                                        @PathVariable MediaType contentType,
                                                        @PathVariable Long contentId) {
        return ResponseEntity.ok(libraryService.getByContent(userId, contentType, contentId));
    }

    @PostMapping
    @Operation(summary = "Добавить сериал или фильм в дневник")
    public ResponseEntity<LibraryEntryDto> create(@RequestHeader(USER_ID_HEADER) Long userId,
                                                 @Valid @RequestBody LibraryEntryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(libraryService.create(userId, request));
    }

    @PutMapping("/{entryId}")
    @Operation(summary = "Полностью обновить запись дневника")
    public ResponseEntity<LibraryEntryDto> update(@RequestHeader(USER_ID_HEADER) Long userId,
                                                 @PathVariable Long entryId,
                                                 @Valid @RequestBody LibraryEntryRequest request) {
        return ResponseEntity.ok(libraryService.update(userId, entryId, request));
    }

    @PatchMapping("/{entryId}/progress")
    @Operation(summary = "Обновить статус и/или прогресс просмотра (сезон/серия)")
    public ResponseEntity<LibraryEntryDto> updateProgress(
            @RequestHeader(USER_ID_HEADER) Long userId,
            @PathVariable Long entryId,
            @RequestParam(required = false) WatchStatus status,
            @RequestParam(required = false) Integer season,
            @RequestParam(required = false) Integer episode) {
        return ResponseEntity.ok(libraryService.updateProgress(userId, entryId, status, season, episode));
    }

    @DeleteMapping("/{entryId}")
    @Operation(summary = "Удалить запись из дневника")
    public ResponseEntity<Void> delete(@RequestHeader(USER_ID_HEADER) Long userId,
                                       @PathVariable Long entryId) {
        libraryService.delete(userId, entryId);
        return ResponseEntity.noContent().build();
    }
}
