package com.kinopoisk.catalog.service;

import com.kinopoisk.catalog.dto.ContentCardDto;
import com.kinopoisk.catalog.dto.ContentPageDto;
import com.kinopoisk.catalog.dto.FilterOptionsDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Единый каталог фильмов и сериалов: общий список, фильтры и пагинация.
 * Сериалы и фильмы выбираются одним SQL-запросом через UNION ALL,
 * поэтому сортировка и постраничная выдача остаются согласованными.
 */
@Service
public class CatalogService {

    public static final String ALL = "ALL";
    public static final String SERIES = "SERIES";
    public static final String MOVIE = "MOVIE";

    private static final Logger log = LoggerFactory.getLogger(CatalogService.class);

    private static final int MAX_PAGE_SIZE = 100;

    private final NamedParameterJdbcTemplate jdbc;

    public CatalogService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public ContentPageDto search(String type,
                                 String query,
                                 String genre,
                                 String country,
                                 String status,
                                 Integer yearFrom,
                                 Integer yearTo,
                                 int page,
                                 int size,
                                 String sort) {
        String normalizedType = normalizeType(type);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        MapSqlParameterSource params = new MapSqlParameterSource();
        String union = buildUnion(normalizedType, normalize(query), normalize(genre), normalize(country),
                normalize(status), yearFrom, yearTo, params);

        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM (" + union + ") c", params, Long.class);
        long totalElements = total == null ? 0L : total;
        int totalPages = totalElements == 0 ? 0 : (int) ((totalElements + safeSize - 1) / safeSize);
        int safePage = totalPages == 0 ? 0 : Math.min(Math.max(page, 0), totalPages - 1);

        List<ContentCardDto> content = List.of();
        if (totalElements > 0) {
            params.addValue("limit", safeSize);
            params.addValue("offset", (long) safePage * safeSize);

            List<ContentRow> rows = jdbc.query(
                    "SELECT * FROM (" + union + ") c " + orderBy(sort) + " LIMIT :limit OFFSET :offset",
                    params,
                    (rs, rowNum) -> mapRow(rs));

            Map<String, Set<String>> genres = loadGenres(rows);
            content = rows.stream()
                    .map(row -> row.toDto(genres.getOrDefault(key(row.mediaType(), row.id()), Set.of())))
                    .toList();
        }

        log.debug("Поиск по каталогу: type={} query={} genre={} country={} status={} page={} size={} найдено={}",
                normalizedType, query, genre, country, status, safePage, safeSize, totalElements);

        return new ContentPageDto(
                content,
                safePage,
                safeSize,
                totalElements,
                totalPages,
                safePage == 0,
                totalPages == 0 || safePage >= totalPages - 1);
    }

    @Transactional(readOnly = true)
    public FilterOptionsDto getFilterOptions(String type) {
        String normalizedType = normalizeType(type);
        boolean series = !MOVIE.equals(normalizedType);
        boolean movies = !SERIES.equals(normalizedType);

        return new FilterOptionsDto(
                distinct("SELECT DISTINCT genre FROM series_genres",
                        "SELECT DISTINCT genre FROM movie_genres",
                        series, movies, String.class),
                distinct("SELECT DISTINCT country FROM series WHERE country IS NOT NULL",
                        "SELECT DISTINCT country FROM movies WHERE country IS NOT NULL",
                        series, movies, String.class),
                distinct("SELECT DISTINCT status FROM series WHERE status IS NOT NULL",
                        "SELECT DISTINCT status FROM movies WHERE status IS NOT NULL",
                        series, movies, String.class),
                distinct("SELECT DISTINCT release_year FROM series WHERE release_year IS NOT NULL",
                        "SELECT DISTINCT release_year FROM movies WHERE release_year IS NOT NULL",
                        series, movies, Integer.class));
    }

    private String buildUnion(String type, String query, String genre, String country, String status,
                              Integer yearFrom, Integer yearTo, MapSqlParameterSource params) {
        List<String> branches = new ArrayList<>(2);
        if (!MOVIE.equals(type)) {
            branches.add("""
                    SELECT 'SERIES' AS media_type, s.id AS id, s.title AS title,
                           s.original_title AS original_title, s.description AS description,
                           s.release_year AS release_year, s.end_year AS end_year,
                           s.country AS country, s.status AS status,
                           s.seasons_count AS seasons_count, s.episodes_count AS episodes_count,
                           s.episode_duration AS episode_duration,
                           CAST(NULL AS INTEGER) AS duration_minutes, s.poster_file AS poster_version
                    FROM series s
                    WHERE %s
                    """.formatted(conditions("s", "series_genres", "series_id",
                    query, genre, country, status, yearFrom, yearTo, params)));
        }
        if (!SERIES.equals(type)) {
            branches.add("""
                    SELECT 'MOVIE' AS media_type, m.id AS id, m.title AS title,
                           m.original_title AS original_title, m.description AS description,
                           m.release_year AS release_year, CAST(NULL AS INTEGER) AS end_year,
                           m.country AS country, m.status AS status,
                           CAST(NULL AS INTEGER) AS seasons_count, CAST(NULL AS INTEGER) AS episodes_count,
                           CAST(NULL AS INTEGER) AS episode_duration,
                           m.duration_minutes AS duration_minutes, m.poster_file AS poster_version
                    FROM movies m
                    WHERE %s
                    """.formatted(conditions("m", "movie_genres", "movie_id",
                    query, genre, country, status, yearFrom, yearTo, params)));
        }
        return String.join(" UNION ALL ", branches);
    }

    private String conditions(String alias, String genreTable, String genreColumn,
                              String query, String genre, String country, String status,
                              Integer yearFrom, Integer yearTo, MapSqlParameterSource params) {
        List<String> parts = new ArrayList<>();
        if (query != null) {
            parts.add("(LOWER(" + alias + ".title) LIKE :q"
                    + " OR LOWER(COALESCE(" + alias + ".original_title, '')) LIKE :q"
                    + " OR LOWER(COALESCE(" + alias + ".description, '')) LIKE :q)");
            params.addValue("q", "%" + query.toLowerCase(Locale.ROOT) + "%");
        }
        if (genre != null) {
            parts.add("EXISTS (SELECT 1 FROM " + genreTable + " g WHERE g." + genreColumn
                    + " = " + alias + ".id AND g.genre = :genre)");
            params.addValue("genre", genre);
        }
        if (country != null) {
            parts.add(alias + ".country = :country");
            params.addValue("country", country);
        }
        if (status != null) {
            parts.add(alias + ".status = :status");
            params.addValue("status", status);
        }
        if (yearFrom != null) {
            parts.add(alias + ".release_year >= :yearFrom");
            params.addValue("yearFrom", yearFrom);
        }
        if (yearTo != null) {
            parts.add(alias + ".release_year <= :yearTo");
            params.addValue("yearTo", yearTo);
        }
        return parts.isEmpty() ? "1 = 1" : String.join(" AND ", parts);
    }

    private String orderBy(String sort) {
        String value = sort == null ? "" : sort.trim();
        return switch (value) {
            case "title" -> "ORDER BY c.title ASC, c.media_type ASC, c.id ASC";
            case "title_desc" -> "ORDER BY c.title DESC, c.media_type ASC, c.id ASC";
            case "year", "year_asc" -> "ORDER BY c.release_year ASC NULLS LAST, c.title ASC, c.media_type ASC, c.id ASC";
            case "year_desc" -> "ORDER BY c.release_year DESC NULLS LAST, c.title ASC, c.media_type ASC, c.id ASC";
            case "seasons_desc" -> "ORDER BY c.seasons_count DESC NULLS LAST, c.title ASC, c.media_type ASC, c.id ASC";
            case "duration_desc" -> "ORDER BY c.duration_minutes DESC NULLS LAST, c.title ASC, c.media_type ASC, c.id ASC";
            default -> "ORDER BY c.release_year DESC NULLS LAST, c.title ASC, c.media_type ASC, c.id ASC";
        };
    }

    private ContentRow mapRow(ResultSet rs) throws SQLException {
        return new ContentRow(
                rs.getString("media_type"),
                rs.getLong("id"),
                rs.getString("title"),
                rs.getString("original_title"),
                rs.getString("description"),
                integer(rs, "release_year"),
                integer(rs, "end_year"),
                rs.getString("country"),
                rs.getString("status"),
                integer(rs, "seasons_count"),
                integer(rs, "episodes_count"),
                integer(rs, "episode_duration"),
                integer(rs, "duration_minutes"),
                rs.getString("poster_version"));
    }

    private Integer integer(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    private Map<String, Set<String>> loadGenres(List<ContentRow> rows) {
        Map<String, Set<String>> result = new HashMap<>();
        List<Long> seriesIds = rows.stream()
                .filter(row -> SERIES.equals(row.mediaType()))
                .map(ContentRow::id)
                .toList();
        List<Long> movieIds = rows.stream()
                .filter(row -> MOVIE.equals(row.mediaType()))
                .map(ContentRow::id)
                .toList();

        if (!seriesIds.isEmpty()) {
            jdbc.query("SELECT series_id, genre FROM series_genres WHERE series_id IN (:ids)",
                    Map.of("ids", seriesIds),
                    (RowCallbackHandler) rs -> result
                            .computeIfAbsent(key(SERIES, rs.getLong("series_id")), k -> new TreeSet<>())
                            .add(rs.getString("genre")));
        }
        if (!movieIds.isEmpty()) {
            jdbc.query("SELECT movie_id, genre FROM movie_genres WHERE movie_id IN (:ids)",
                    Map.of("ids", movieIds),
                    (RowCallbackHandler) rs -> result
                            .computeIfAbsent(key(MOVIE, rs.getLong("movie_id")), k -> new TreeSet<>())
                            .add(rs.getString("genre")));
        }
        return result;
    }

    private <T> List<T> distinct(String seriesSql, String movieSql, boolean series, boolean movies, Class<T> type) {
        List<String> parts = new ArrayList<>(2);
        if (series) {
            parts.add(seriesSql);
        }
        if (movies) {
            parts.add(movieSql);
        }
        return jdbc.getJdbcTemplate().queryForList(String.join(" UNION ", parts) + " ORDER BY 1", type);
    }

    private String key(String mediaType, Long id) {
        return mediaType + ":" + id;
    }

    private String normalizeType(String type) {
        if (type == null || type.isBlank()) {
            return ALL;
        }
        String value = type.trim().toUpperCase(Locale.ROOT);
        return switch (value) {
            case SERIES, MOVIE -> value;
            default -> ALL;
        };
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record ContentRow(String mediaType, Long id, String title, String originalTitle,
                              String description, Integer releaseYear, Integer endYear,
                              String country, String status, Integer seasonsCount,
                              Integer episodesCount, Integer episodeDuration, Integer durationMinutes,
                              String posterVersion) {

        private ContentCardDto toDto(Set<String> genres) {
            return new ContentCardDto(mediaType, id, title, originalTitle, description, releaseYear,
                    endYear, country, status, seasonsCount, episodesCount, episodeDuration,
                    durationMinutes, genres, posterVersion);
        }
    }
}
