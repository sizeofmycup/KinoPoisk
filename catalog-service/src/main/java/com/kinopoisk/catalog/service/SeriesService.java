package com.kinopoisk.catalog.service;

import com.kinopoisk.catalog.domain.Series;
import com.kinopoisk.catalog.dto.FilterOptionsDto;
import com.kinopoisk.catalog.dto.SeriesCreateRequest;
import com.kinopoisk.catalog.dto.SeriesDto;
import com.kinopoisk.catalog.dto.SeriesPageDto;
import com.kinopoisk.catalog.dto.SeriesUpdateRequest;
import com.kinopoisk.catalog.exception.NotFoundException;
import com.kinopoisk.catalog.repository.SeriesRepository;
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
public class SeriesService {

    private static final Logger log = LoggerFactory.getLogger(SeriesService.class);

    private static final int MAX_PAGE_SIZE = 100;

    /** Статусы, которые администратор может выбрать при создании сериала. */
    public static final Set<String> ALLOWED_STATUSES = Set.of("Идёт", "Завершён");

    private final SeriesRepository repository;
    private final PosterStorage posterStorage;

    public SeriesService(SeriesRepository repository, PosterStorage posterStorage) {
        this.repository = repository;
        this.posterStorage = posterStorage;
    }

    @Transactional(readOnly = true)
    public SeriesPageDto search(String query,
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

        Page<Series> result = repository.search(
                normalize(query), normalize(genre), normalize(country), normalize(status),
                yearFrom, yearTo, pageable);

        log.debug("Поиск сериалов: query={} genre={} country={} status={} page={} size={} найдено={}",
                query, genre, country, status, page, size, result.getTotalElements());

        return new SeriesPageDto(
                result.getContent().stream().map(SeriesDto::from).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast());
    }

    @Transactional(readOnly = true)
    public SeriesDto getById(Long id) {
        return SeriesDto.from(findSeries(id));
    }

    @Transactional(readOnly = true)
    public List<SeriesDto> getByIds(List<Long> ids) {
        return repository.findAllById(ids).stream().map(SeriesDto::from).toList();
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
     * Создаёт сериал. Если указана ссылка на обложку, картинка скачивается и
     * сохраняется локально, чтобы каталог не зависел от внешнего сайта.
     */
    @Transactional
    public SeriesDto create(SeriesCreateRequest request) {
        String status = validateStatus(request.status(), request.releaseYear(), request.endYear());

        String posterFile = null;
        if (hasText(request.posterUrl())) {
            posterFile = posterStorage.storeFromUrl(request.posterUrl());
        }

        Series series = Series.builder()
                .title(request.title().trim())
                .originalTitle(trimToNull(request.originalTitle()))
                .description(trimToNull(request.description()))
                .releaseYear(request.releaseYear())
                .endYear(request.endYear())
                .country(trimToNull(request.country()))
                .status(status)
                .seasonsCount(request.seasonsCount())
                .episodesCount(request.episodesCount())
                .episodeDuration(request.episodeDuration())
                .posterFile(posterFile)
                .createdAt(Instant.now())
                .genres(normalizeGenres(request.genres()))
                .build();
        try {
            Series saved = repository.save(series);
            log.info("Создан сериал id={} title='{}'", saved.getId(), saved.getTitle());
            return SeriesDto.from(saved);
        } catch (RuntimeException ex) {
            posterStorage.delete(posterFile);
            throw ex;
        }
    }

    @Transactional
    public SeriesDto update(Long id, SeriesUpdateRequest request) {
        Series series = findSeries(id);
        String status = validateStatus(request.status(), request.releaseYear(), request.endYear());

        series.setTitle(request.title().trim());
        series.setOriginalTitle(trimToNull(request.originalTitle()));
        series.setDescription(trimToNull(request.description()));
        series.setReleaseYear(request.releaseYear());
        series.setEndYear(request.endYear());
        series.setCountry(trimToNull(request.country()));
        series.setStatus(status);
        series.setSeasonsCount(request.seasonsCount());
        series.setEpisodesCount(request.episodesCount());
        series.setEpisodeDuration(request.episodeDuration());
        series.setGenres(normalizeGenres(request.genres()));

        Series saved = repository.save(series);
        log.info("Обновлён сериал id={} title='{}'", id, saved.getTitle());
        return SeriesDto.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        Series series = findSeries(id);
        repository.delete(series);
        posterStorage.delete(series.getPosterFile());
        log.info("Удалён сериал id={}", id);
    }

    @Transactional
    public void updatePoster(Long id, String posterFile) {
        Series series = findSeries(id);
        String previous = series.getPosterFile();
        series.setPosterFile(posterFile);
        repository.save(series);
        if (previous != null && !previous.equals(posterFile)) {
            posterStorage.delete(previous);
        }
    }

    private String validateStatus(String status, Integer releaseYear, Integer endYear) {
        String trimmed = status == null ? "" : status.trim();
        if (!ALLOWED_STATUSES.contains(trimmed)) {
            throw new IllegalArgumentException("Недопустимый статус сериала: " + status);
        }
        if (endYear != null && releaseYear != null && endYear < releaseYear) {
            throw new IllegalArgumentException("Год окончания не может быть раньше года выпуска");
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

    private Series findSeries(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Сериал не найден: id=" + id));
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
            case "seasons_desc" -> Sort.by(Sort.Direction.DESC, "seasonsCount");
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
