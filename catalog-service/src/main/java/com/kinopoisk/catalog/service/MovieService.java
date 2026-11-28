package com.kinopoisk.catalog.service;

import com.kinopoisk.catalog.domain.Movie;
import com.kinopoisk.catalog.dto.FilterOptionsDto;
import com.kinopoisk.catalog.dto.MovieCreateRequest;
import com.kinopoisk.catalog.dto.MovieDto;
import com.kinopoisk.catalog.dto.MoviePageDto;
import com.kinopoisk.catalog.dto.MovieUpdateRequest;
import com.kinopoisk.catalog.exception.NotFoundException;
import com.kinopoisk.catalog.repository.MovieRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@Service
public class MovieService {

    private static final Logger log = LoggerFactory.getLogger(MovieService.class);

    private static final int MAX_PAGE_SIZE = 100;

    /** Статусы, которые администратор может выбрать при создании фильма. */
    public static final Set<String> ALLOWED_STATUSES = Set.of("Вышел");

    private final MovieRepository repository;
    private final PosterStorage posterStorage;

    public MovieService(MovieRepository repository, PosterStorage posterStorage) {
        this.repository = repository;
        this.posterStorage = posterStorage;
    }

    @Transactional(readOnly = true)
    public MoviePageDto search(String query,
                              String genre,
                              String country,
                              String status,
                              Integer yearFrom,
                              Integer yearTo,
                              int page,
                              int size,
                              String sort) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                resolveSort(sort));

        Page<Movie> result = repository.search(
                normalize(query), normalize(genre), normalize(country), normalize(status),
                yearFrom, yearTo, pageable);

        log.debug("Поиск фильмов: query={} genre={} country={} status={} page={} size={} найдено={}",
                query, genre, country, status, page, size, result.getTotalElements());

        return new MoviePageDto(
                result.getContent().stream().map(MovieDto::from).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast());
    }

    @Transactional(readOnly = true)
    public MovieDto getById(Long id) {
        return MovieDto.from(findMovie(id));
    }

    @Transactional(readOnly = true)
    public List<MovieDto> getByIds(List<Long> ids) {
        return repository.findAllById(ids).stream().map(MovieDto::from).toList();
    }

    @Transactional(readOnly = true)
    public FilterOptionsDto getFilterOptions() {
        return new FilterOptionsDto(
                repository.findAllGenres(),
                repository.findAllCountries(),
                repository.findAllStatuses(),
                repository.findAllReleaseYears());
    }

    /**
     * Создаёт фильм. Если указана ссылка на обложку, картинка скачивается и
     * сохраняется локально, чтобы каталог не зависел от внешнего сайта.
     */
    @Transactional
    public MovieDto create(MovieCreateRequest request) {
        String status = validateStatus(request.status());

        String posterFile = null;
        if (hasText(request.posterUrl())) {
            posterFile = posterStorage.storeFromUrl(request.posterUrl());
        }

        Movie movie = Movie.builder()
                .title(request.title().trim())
                .originalTitle(trimToNull(request.originalTitle()))
                .description(trimToNull(request.description()))
                .releaseYear(request.releaseYear())
                .country(trimToNull(request.country()))
                .status(status)
                .durationMinutes(request.durationMinutes())
                .posterFile(posterFile)
                .createdAt(Instant.now())
                .genres(normalizeGenres(request.genres()))
                .build();
        try {
            Movie saved = repository.save(movie);
            log.info("Создан фильм id={} title='{}'", saved.getId(), saved.getTitle());
            return MovieDto.from(saved);
        } catch (RuntimeException ex) {
            posterStorage.delete(posterFile);
            throw ex;
        }
    }

    @Transactional
    public MovieDto update(Long id, MovieUpdateRequest request) {
        Movie movie = findMovie(id);
        String status = validateStatus(request.status());

        movie.setTitle(request.title().trim());
        movie.setOriginalTitle(trimToNull(request.originalTitle()));
        movie.setDescription(trimToNull(request.description()));
        movie.setReleaseYear(request.releaseYear());
        movie.setCountry(trimToNull(request.country()));
        movie.setStatus(status);
        movie.setDurationMinutes(request.durationMinutes());
        movie.setGenres(normalizeGenres(request.genres()));

        Movie saved = repository.save(movie);
        log.info("Обновлён фильм id={} title='{}'", id, saved.getTitle());
        return MovieDto.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        Movie movie = findMovie(id);
        repository.delete(movie);
        posterStorage.delete(movie.getPosterFile());
        log.info("Удалён фильм id={}", id);
    }

    @Transactional
    public void updatePoster(Long id, String posterFile) {
        Movie movie = findMovie(id);
        String previous = movie.getPosterFile();
        movie.setPosterFile(posterFile);
        repository.save(movie);
        if (previous != null && !previous.equals(posterFile)) {
            posterStorage.delete(previous);
        }
    }

    private String validateStatus(String status) {
        String trimmed = status == null ? "" : status.trim();
        if (!ALLOWED_STATUSES.contains(trimmed)) {
            throw new IllegalArgumentException("Недопустимый статус фильма: " + status);
        }
        return trimmed;
    }

    private Set<String> normalizeGenres(List<String> genres) {
        Set<String> result = new TreeSet<>();
        if (genres != null) {
            for (String genre : genres) {
                if (genre != null && !genre.trim().isEmpty()) {
                    result.add(genre.trim());
                }
            }
        }
        if (result.isEmpty()) {
            throw new IllegalArgumentException("Укажите хотя бы один жанр");
        }
        return result;
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private String trimToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private Movie findMovie(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Фильм не найден: id=" + id));
    }

    private Sort resolveSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "releaseYear").and(Sort.by(Sort.Direction.ASC, "title"));
        }
        return switch (sort) {
            case "title" -> Sort.by(Sort.Direction.ASC, "title");
            case "title_desc" -> Sort.by(Sort.Direction.DESC, "title");
            case "year" -> Sort.by(Sort.Direction.ASC, "releaseYear");
            case "year_desc" -> Sort.by(Sort.Direction.DESC, "releaseYear");
            case "duration_desc" -> Sort.by(Sort.Direction.DESC, "durationMinutes");
            default -> Sort.by(Sort.Direction.DESC, "releaseYear").and(Sort.by(Sort.Direction.ASC, "title"));
        };
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
