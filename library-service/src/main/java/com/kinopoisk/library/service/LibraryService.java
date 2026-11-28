package com.kinopoisk.library.service;

import com.kinopoisk.library.client.CatalogClient;
import com.kinopoisk.library.domain.LibraryEntry;
import com.kinopoisk.library.domain.MediaType;
import com.kinopoisk.library.domain.WatchStatus;
import com.kinopoisk.library.dto.ContentSummaryDto;
import com.kinopoisk.library.dto.LibraryEntryDto;
import com.kinopoisk.library.dto.LibraryEntryRequest;
import com.kinopoisk.library.dto.LibraryStatsDto;
import com.kinopoisk.library.exception.BadRequestException;
import com.kinopoisk.library.exception.ConflictException;
import com.kinopoisk.library.exception.NotFoundException;
import com.kinopoisk.library.repository.LibraryEntryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class LibraryService {

    private static final Logger log = LoggerFactory.getLogger(LibraryService.class);

    private static final int MAX_PAGE_SIZE = 100;

    private final LibraryEntryRepository repository;
    private final CatalogClient catalogClient;

    public LibraryService(LibraryEntryRepository repository, CatalogClient catalogClient) {
        this.repository = repository;
        this.catalogClient = catalogClient;
    }

    @Transactional
    public LibraryEntryDto create(Long userId, LibraryEntryRequest request) {
        MediaType contentType = request.contentType();
        Long contentId = request.contentId();

        if (repository.existsByUserIdAndContentTypeAndContentId(userId, contentType, contentId)) {
            throw new ConflictException("Запись уже существует: " + contentType + " id=" + contentId);
        }

        Instant now = Instant.now();
        LibraryEntry entry = LibraryEntry.builder()
                .userId(userId)
                .contentId(contentId)
                .contentType(contentType)
                .status(request.status())
                .currentSeason(0)
                .currentEpisode(0)
                .note(request.note())
                .createdAt(now)
                .updatedAt(now)
                .build();

        applyProgress(entry, request.status(), request.currentSeason(), request.currentEpisode(),
                resolveContent(contentType, contentId));

        LibraryEntry saved = repository.save(entry);
        log.info("Создана запись дневника id={} userId={} content={} id={} status={}",
                saved.getId(), userId, saved.getContentType(), saved.getContentId(), saved.getStatus());
        return toDto(saved);
    }

    @Transactional
    public LibraryEntryDto update(Long userId, Long entryId, LibraryEntryRequest request) {
        LibraryEntry entry = findOwned(userId, entryId);
        MediaType contentType = request.contentType();
        Long contentId = request.contentId();

        boolean contentChanged = !entry.getContentType().equals(contentType) || !entry.getContentId().equals(contentId);
        if (contentChanged
                && repository.existsByUserIdAndContentTypeAndContentId(userId, contentType, contentId)) {
            throw new ConflictException("Запись уже существует: " + contentType + " id=" + contentId);
        }

        entry.setContentType(contentType);
        entry.setContentId(contentId);
        entry.setStatus(request.status());
        entry.setNote(request.note());
        entry.setUpdatedAt(Instant.now());

        applyProgress(entry, request.status(), request.currentSeason(), request.currentEpisode(),
                resolveContent(contentType, contentId));

        LibraryEntry saved = repository.save(entry);
        log.info("Обновлена запись дневника id={} userId={} status={}", saved.getId(), userId, saved.getStatus());
        return toDto(saved);
    }

    @Transactional
    public LibraryEntryDto updateProgress(Long userId, Long entryId, WatchStatus status,
                                          Integer season, Integer episode) {
        LibraryEntry entry = findOwned(userId, entryId);
        WatchStatus effectiveStatus = status != null ? status : entry.getStatus();

        entry.setStatus(effectiveStatus);
        applyProgress(entry, effectiveStatus, season, episode,
                resolveContent(entry.getContentType(), entry.getContentId()));
        entry.setUpdatedAt(Instant.now());

        LibraryEntry saved = repository.save(entry);
        log.info("Обновлён прогресс id={} userId={} status={} S{}E{}",
                saved.getId(), userId, saved.getStatus(), saved.getCurrentSeason(), saved.getCurrentEpisode());
        return toDto(saved);
    }

    @Transactional
    public void delete(Long userId, Long entryId) {
        LibraryEntry entry = findOwned(userId, entryId);
        repository.delete(entry);
        log.info("Удалена запись дневника id={} userId={}", entryId, userId);
    }

    @Transactional(readOnly = true)
    public LibraryEntryDto getById(Long userId, Long entryId) {
        return toDto(findOwned(userId, entryId));
    }

    @Transactional(readOnly = true)
    public LibraryEntryDto getByContent(Long userId, MediaType contentType, Long contentId) {
        LibraryEntry entry = repository.findByUserIdAndContentTypeAndContentId(userId, contentType, contentId)
                .orElseThrow(() -> new NotFoundException(
                        "Запись не найдена: " + contentType + " id=" + contentId));
        return toDto(entry);
    }

    @Transactional(readOnly = true)
    public Page<LibraryEntryDto> list(Long userId, WatchStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "updatedAt"));

        Page<LibraryEntry> entries = status == null
                ? repository.findByUserId(userId, pageable)
                : repository.findByUserIdAndStatus(userId, status, pageable);

        List<LibraryEntryDto> content = enrich(entries.getContent());
        return new PageImpl<>(content, pageable, entries.getTotalElements());
    }

    @Transactional(readOnly = true)
    public LibraryStatsDto stats(Long userId) {
        long total = repository.countByUserId(userId);
        long watching = repository.countByUserIdAndStatus(userId, WatchStatus.WATCHING);
        long completed = repository.countByUserIdAndStatus(userId, WatchStatus.COMPLETED);
        long dropped = repository.countByUserIdAndStatus(userId, WatchStatus.DROPPED);
        long planned = repository.countByUserIdAndStatus(userId, WatchStatus.PLANNED);
        return new LibraryStatsDto(total, watching, completed, dropped, planned);
    }

    private void applyProgress(LibraryEntry entry, WatchStatus status, Integer season, Integer episode,
                               ContentSummaryDto summary) {
        if (entry.getContentType() == MediaType.MOVIE) {
            entry.setCurrentSeason(0);
            entry.setCurrentEpisode(0);
            return;
        }

        boolean known = summary != null && Boolean.TRUE.equals(summary.available());
        Integer maxSeason = known ? summary.seasonsCount() : null;
        Integer maxEpisode = known ? summary.episodesCount() : null;

        if (status == WatchStatus.COMPLETED) {
            entry.setCurrentSeason(maxSeason != null ? maxSeason : entry.getCurrentSeason());
            entry.setCurrentEpisode(maxEpisode != null ? maxEpisode : entry.getCurrentEpisode());
            return;
        }

        if (season != null) {
            if (maxSeason != null && season > maxSeason) {
                throw new BadRequestException("Сезон не может быть больше " + maxSeason);
            }
            entry.setCurrentSeason(season);
        }
        if (episode != null) {
            if (maxEpisode != null && episode > maxEpisode) {
                throw new BadRequestException("Серия не может быть больше " + maxEpisode);
            }
            entry.setCurrentEpisode(episode);
        }
    }

    private LibraryEntry findOwned(Long userId, Long entryId) {
        LibraryEntry entry = repository.findById(entryId)
                .orElseThrow(() -> new NotFoundException("Запись дневника не найдена: id=" + entryId));
        if (!entry.getUserId().equals(userId)) {
            throw new NotFoundException("Запись дневника не найдена: id=" + entryId);
        }
        return entry;
    }

    private List<LibraryEntryDto> enrich(List<LibraryEntry> entries) {
        if (entries.isEmpty()) {
            return List.of();
        }

        List<Long> seriesIds = entries.stream()
                .filter(entry -> entry.getContentType() == MediaType.SERIES)
                .map(LibraryEntry::getContentId)
                .distinct()
                .toList();
        List<Long> movieIds = entries.stream()
                .filter(entry -> entry.getContentType() == MediaType.MOVIE)
                .map(LibraryEntry::getContentId)
                .distinct()
                .toList();

        Map<Long, ContentSummaryDto> seriesById = fetchSummaries(seriesIds, MediaType.SERIES);
        Map<Long, ContentSummaryDto> moviesById = fetchSummaries(movieIds, MediaType.MOVIE);

        return entries.stream()
                .map(entry -> {
                    Map<Long, ContentSummaryDto> source =
                            entry.getContentType() == MediaType.MOVIE ? moviesById : seriesById;
                    ContentSummaryDto summary = source.getOrDefault(entry.getContentId(),
                            ContentSummaryDto.unavailable(entry.getContentId()));
                    return LibraryEntryDto.from(entry, summary);
                })
                .toList();
    }

    private Map<Long, ContentSummaryDto> fetchSummaries(List<Long> ids, MediaType contentType) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        try {
            List<ContentSummaryDto> summaries = contentType == MediaType.MOVIE
                    ? catalogClient.getMoviesByIds(ids)
                    : catalogClient.getSeriesByIds(ids);
            if (summaries == null || summaries.isEmpty()) {
                return Map.of();
            }
            Map<Long, ContentSummaryDto> result = new HashMap<>();
            summaries.stream()
                    .filter(summary -> summary != null && summary.id() != null)
                    .forEach(summary -> result.putIfAbsent(summary.id(), summary));
            return result;
        } catch (Exception ex) {
            log.warn("Не удалось получить данные каталога: {}", ex.getMessage());
            return Map.of();
        }
    }

    private ContentSummaryDto resolveContent(MediaType contentType, Long contentId) {
        try {
            ContentSummaryDto summary = contentType == MediaType.MOVIE
                    ? catalogClient.getMovie(contentId)
                    : catalogClient.getSeries(contentId);
            return summary;
        } catch (Exception ex) {
            log.warn("Не удалось получить {} id={}: {}", contentType, contentId, ex.getMessage());
            return null;
        }
    }

    private LibraryEntryDto toDto(LibraryEntry entry) {
        ContentSummaryDto summary = resolveContent(entry.getContentType(), entry.getContentId());
        return LibraryEntryDto.from(entry,
                summary == null ? ContentSummaryDto.unavailable(entry.getContentId()) : summary);
    }
}
