package com.kinopoisk.catalog.web;

import com.kinopoisk.catalog.domain.Movie;
import com.kinopoisk.catalog.domain.Series;
import com.kinopoisk.catalog.exception.NotFoundException;
import com.kinopoisk.catalog.repository.MovieRepository;
import com.kinopoisk.catalog.repository.SeriesRepository;
import com.kinopoisk.catalog.service.MovieService;
import com.kinopoisk.catalog.service.PosterRenderer;
import com.kinopoisk.catalog.service.PosterStorage;
import com.kinopoisk.catalog.service.SeriesService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
import java.util.Locale;

@RestController
@RequestMapping("/api/posters")
@Tag(name = "Обложки", description = "Обложки сериалов и фильмов")
public class PosterController {

    private static final MediaType IMAGE_SVG = MediaType.valueOf("image/svg+xml");

    private final SeriesRepository seriesRepository;
    private final MovieRepository movieRepository;
    private final PosterRenderer renderer;
    private final PosterStorage storage;
    private final SeriesService seriesService;
    private final MovieService movieService;
    private final AdminGuard adminGuard;

    public PosterController(SeriesRepository seriesRepository,
                            MovieRepository movieRepository,
                            PosterRenderer renderer,
                            PosterStorage storage,
                            SeriesService seriesService,
                            MovieService movieService,
                            AdminGuard adminGuard) {
        this.seriesRepository = seriesRepository;
        this.movieRepository = movieRepository;
        this.renderer = renderer;
        this.storage = storage;
        this.seriesService = seriesService;
        this.movieService = movieService;
        this.adminGuard = adminGuard;
    }

    @GetMapping("/{kind}/{id}")
    @Operation(summary = "Обложка сериала или фильма: загруженная картинка либо сгенерированная заглушка")
    public ResponseEntity<byte[]> poster(@PathVariable String kind, @PathVariable Long id) {
        String normalizedKind = normalizeKind(kind);
        PosterTarget target = find(normalizedKind, id);

        if (target.posterFile() != null) {
            byte[] data = storage.read(target.posterFile());
            if (data != null && data.length > 0) {
                return ResponseEntity.ok()
                        .contentType(storage.contentType(target.posterFile()))
                        .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                        .header("X-Content-Type-Options", "nosniff")
                        .body(data);
            }
        }

        return ResponseEntity.ok()
                .contentType(IMAGE_SVG)
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)))
                .body(target.svg());
    }

    @PostMapping(value = "/{kind}/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Загрузить обложку файлом или по ссылке (только ADMIN)")
    public ResponseEntity<Void> upload(@RequestHeader(value = "X-User-Role", required = false) String role,
                                       @PathVariable String kind,
                                       @PathVariable Long id,
                                       @RequestParam(value = "file", required = false) MultipartFile file,
                                       @RequestParam(value = "url", required = false) String url) {
        adminGuard.requireAdmin(role);
        String normalizedKind = normalizeKind(kind);
        find(normalizedKind, id);

        String stored;
        if (url != null && !url.trim().isEmpty()) {
            stored = storage.storeFromUrl(url);
        } else {
            if (file == null || file.isEmpty()) {
                throw new IllegalArgumentException("Выберите файл обложки или укажите ссылку");
            }
            if (file.getSize() > PosterStorage.MAX_SIZE_BYTES) {
                throw new IllegalArgumentException("Размер обложки не должен превышать 5 МБ");
            }
            byte[] data;
            try {
                data = file.getBytes();
            } catch (IOException ex) {
                throw new IllegalArgumentException("Не удалось прочитать файл обложки");
            }
            stored = storage.store(data);
        }

        if ("series".equals(normalizedKind)) {
            seriesService.updatePoster(id, stored);
        } else {
            movieService.updatePoster(id, stored);
        }
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{kind}/{id}")
    @Operation(summary = "Удалить обложку, вернуть заглушку (только ADMIN)")
    public ResponseEntity<Void> deletePoster(@RequestHeader(value = "X-User-Role", required = false) String role,
                                             @PathVariable String kind,
                                             @PathVariable Long id) {
        adminGuard.requireAdmin(role);
        String normalizedKind = normalizeKind(kind);
        find(normalizedKind, id);
        if ("series".equals(normalizedKind)) {
            seriesService.updatePoster(id, null);
        } else {
            movieService.updatePoster(id, null);
        }
        return ResponseEntity.noContent().build();
    }

    private PosterTarget find(String kind, Long id) {
        return switch (kind) {
            case "series" -> {
                Series series = seriesRepository.findById(id)
                        .orElseThrow(() -> new NotFoundException("Обложка не найдена: сериал id=" + id));
                yield new PosterTarget(series.getPosterFile(), renderer.render(series.getTitle(), "series"));
            }
            case "movie" -> {
                Movie movie = movieRepository.findById(id)
                        .orElseThrow(() -> new NotFoundException("Обложка не найдена: фильм id=" + id));
                yield new PosterTarget(movie.getPosterFile(), renderer.render(movie.getTitle(), "movie"));
            }
            default -> throw new NotFoundException("Неизвестный тип обложки: " + kind);
        };
    }

    private String normalizeKind(String kind) {
        return kind == null ? "" : kind.toLowerCase(Locale.ROOT);
    }

    private record PosterTarget(String posterFile, byte[] svg) {
    }
}
