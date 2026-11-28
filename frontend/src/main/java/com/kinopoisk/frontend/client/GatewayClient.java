package com.kinopoisk.frontend.client;

import com.kinopoisk.frontend.config.GatewayProperties;
import com.kinopoisk.frontend.dto.AuthResponseView;
import com.kinopoisk.frontend.dto.ContentCardView;
import com.kinopoisk.frontend.dto.ContentCreatedView;
import com.kinopoisk.frontend.dto.ContentPageView;
import com.kinopoisk.frontend.dto.FilterOptionsView;
import com.kinopoisk.frontend.dto.LibraryEntryView;
import com.kinopoisk.frontend.dto.LibraryStatsView;
import com.kinopoisk.frontend.dto.PageView;
import com.kinopoisk.frontend.dto.RatingView;
import com.kinopoisk.frontend.dto.ReviewView;
import com.kinopoisk.frontend.dto.UserView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
public class GatewayClient {

    private static final Logger log = LoggerFactory.getLogger(GatewayClient.class);

    private final RestClient client;

    public GatewayClient(RestClient.Builder builder, GatewayProperties properties) {
        this.client = builder.baseUrl(properties.baseUrl()).build();
    }

    /* ------------------------------------------------------------------ каталог */

    public ContentPageView searchCatalog(String mediaType, String query, String genre, String country,
                                         String status, Integer yearFrom, Integer yearTo,
                                         int page, int size, String sort) {
        String type = mediaType == null || mediaType.isBlank() ? ContentCardView.ALL : mediaType;
        try {
            ContentPageView result = client.get()
                    .uri(uriBuilder -> {
                        var b = uriBuilder.path("/api/catalog")
                                .queryParam("type", type)
                                .queryParam("page", page)
                                .queryParam("size", size);
                        if (notBlank(query)) {
                            b.queryParam("q", query);
                        }
                        if (notBlank(genre)) {
                            b.queryParam("genre", genre);
                        }
                        if (notBlank(country)) {
                            b.queryParam("country", country);
                        }
                        if (notBlank(status)) {
                            b.queryParam("status", status);
                        }
                        if (yearFrom != null) {
                            b.queryParam("yearFrom", yearFrom);
                        }
                        if (yearTo != null) {
                            b.queryParam("yearTo", yearTo);
                        }
                        if (notBlank(sort)) {
                            b.queryParam("sort", sort);
                        }
                        return b.build();
                    })
                    .retrieve()
                    .body(ContentPageView.class);
            return result == null ? new ContentPageView() : result;
        } catch (Exception ex) {
            log.warn("Каталог недоступен: {}", ex.getMessage());
            return new ContentPageView();
        }
    }

    public Optional<ContentCardView> getSeries(Long id) {
        return getContent("/api/series/{id}", id, ContentCardView.SERIES);
    }

    public Optional<ContentCardView> getMovie(Long id) {
        return getContent("/api/movies/{id}", id, ContentCardView.MOVIE);
    }

    private Optional<ContentCardView> getContent(String path, Long id, String mediaType) {
        try {
            ContentCardView content = client.get()
                    .uri(path, id)
                    .retrieve()
                    .body(ContentCardView.class);
            if (content == null) {
                return Optional.empty();
            }
            content.setMediaType(mediaType);
            return Optional.of(content);
        } catch (Exception ex) {
            log.debug("Не удалось получить {} id={}: {}", mediaType, id, ex.getMessage());
            return Optional.empty();
        }
    }

    public FilterOptionsView getCatalogFilterOptions(String mediaType) {
        String type = mediaType == null || mediaType.isBlank() ? ContentCardView.ALL : mediaType;
        try {
            FilterOptionsView options = client.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/catalog/filters").queryParam("type", type).build())
                    .retrieve()
                    .body(FilterOptionsView.class);
            return options == null ? new FilterOptionsView() : options;
        } catch (Exception ex) {
            log.warn("Не удалось загрузить фильтры каталога: {}", ex.getMessage());
            return new FilterOptionsView();
        }
    }

    public PosterImage getPoster(String kind, Long id) {
        try {
            ResponseEntity<byte[]> response = client.get()
                    .uri("/api/posters/{kind}/{id}", kind, id)
                    .retrieve()
                    .toEntity(byte[].class);
            byte[] bytes = response.getBody();
            if (bytes == null || bytes.length == 0) {
                return null;
            }
            MediaType contentType = response.getHeaders().getContentType();
            return new PosterImage(bytes, contentType == null
                    ? MediaType.valueOf("image/svg+xml")
                    : contentType);
        } catch (Exception ex) {
            log.debug("Не удалось получить обложку {} id={}: {}", kind, id, ex.getMessage());
            return null;
        }
    }

    /* ------------------------------------------------------------------ админ: создание контента */

    public ContentCreatedView createSeries(String token, Map<String, Object> body) {
        return client.post()
                .uri("/api/series")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(ContentCreatedView.class);
    }

    public ContentCreatedView createMovie(String token, Map<String, Object> body) {
        return client.post()
                .uri("/api/movies")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(ContentCreatedView.class);
    }

    public void uploadPoster(String token, String kind, Long contentId,
                             byte[] data, String filename, String contentType) {
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("file", new ByteArrayResource(data) {
            @Override
            public String getFilename() {
                return filename == null || filename.isBlank() ? "poster" : filename;
            }
        });
        client.post()
                .uri("/api/posters/{kind}/{id}", kind, contentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts)
                .retrieve()
                .toBodilessEntity();
    }

    /** В байтах обложки вместе с типом содержимого, чтобы прокси отдал картинку корректно. */
    public record PosterImage(byte[] data, MediaType contentType) {
    }

    public void updateSeries(String token, Long contentId, Map<String, Object> body) {
        client.put()
                .uri("/api/series/{id}", contentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    public void updateMovie(String token, Long contentId, Map<String, Object> body) {
        client.put()
                .uri("/api/movies/{id}", contentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    public void deleteContent(String token, String kind, Long contentId) {
        client.delete()
                .uri("/api/{kind}/{id}", "movie".equals(kind) ? "movies" : "series", contentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .toBodilessEntity();
    }

    public void uploadPosterFromUrl(String token, String kind, Long contentId, String url) {
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("url", url);
        client.post()
                .uri("/api/posters/{kind}/{id}", kind, contentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts)
                .retrieve()
                .toBodilessEntity();
    }

    public void deletePoster(String token, String kind, Long contentId) {
        client.delete()
                .uri("/api/posters/{kind}/{id}", kind, contentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .toBodilessEntity();
    }

    /* ------------------------------------------------------------------ отзывы */

    public Map<Long, RatingView> getRatings(String mediaType, List<Long> contentIds) {
        if (contentIds == null || contentIds.isEmpty()) {
            return Map.of();
        }
        try {
            String ids = contentIds.stream().map(String::valueOf).collect(Collectors.joining(","));
            Map<Long, RatingView> result = client.get()
                    .uri("/api/reviews/ratings?mediaType=" + mediaType + "&ids=" + ids)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<Long, RatingView>>() {
                    });
            return result == null ? Map.of() : result;
        } catch (Exception ex) {
            log.warn("Не удалось получить оценки: {}", ex.getMessage());
            return Map.of();
        }
    }

    public Optional<RatingView> getRating(String mediaType, Long contentId) {
        try {
            return Optional.ofNullable(client.get()
                    .uri("/api/reviews/content/{mediaType}/{id}/rating", mediaType, contentId)
                    .retrieve()
                    .body(RatingView.class));
        } catch (Exception ex) {
            log.debug("Не удалось получить рейтинг {} id={}: {}", mediaType, contentId, ex.getMessage());
            return Optional.empty();
        }
    }

    public PageView<ReviewView> getReviews(String mediaType, Long contentId, int page, int size) {
        try {
            PageView<ReviewView> result = client.get()
                    .uri("/api/reviews/content/{mediaType}/{id}?page={page}&size={size}",
                            mediaType, contentId, page, size)
                    .retrieve()
                    .body(new ParameterizedTypeReference<PageView<ReviewView>>() {
                    });
            return result == null ? new PageView<>() : result;
        } catch (Exception ex) {
            log.warn("Не удалось загрузить отзывы: {}", ex.getMessage());
            return new PageView<>();
        }
    }

    public Optional<ReviewView> getMyReview(String token, String mediaType, Long contentId) {
        try {
            return Optional.ofNullable(client.get()
                    .uri("/api/reviews/me/content/{mediaType}/{id}", mediaType, contentId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(ReviewView.class));
        } catch (Exception ex) {
            log.debug("Отзыв отсутствует: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public ReviewView upsertReview(String token, String mediaType, Long contentId, Integer rating, String text) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("mediaType", mediaType);
        body.put("contentId", contentId);
        body.put("rating", rating);
        body.put("text", text == null ? "" : text);
        return client.post()
                .uri("/api/reviews/upsert")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .body(body)
                .retrieve()
                .body(ReviewView.class);
    }

    public void deleteReview(String token, Long reviewId) {
        client.delete()
                .uri("/api/reviews/{id}", reviewId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .toBodilessEntity();
    }

    /* ------------------------------------------------------------------ пользователи */

    public AuthResponseView register(String username, String email, String password, String displayName) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("email", email);
        body.put("password", password);
        body.put("displayName", displayName);
        return client.post().uri("/api/users/register").body(body).retrieve().body(AuthResponseView.class);
    }

    public AuthResponseView login(String username, String password) {
        Map<String, Object> body = Map.of("username", username, "password", password);
        return client.post().uri("/api/users/login").body(body).retrieve().body(AuthResponseView.class);
    }

    public Optional<UserView> getCurrentUser(String token) {
        try {
            return Optional.ofNullable(client.get()
                    .uri("/api/users/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(UserView.class));
        } catch (Exception ex) {
            log.debug("Не удалось получить профиль: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public UserView updateProfile(String token, String displayName, String bio, String email) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("displayName", displayName);
        body.put("bio", bio);
        body.put("email", email);
        return client.put()
                .uri("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .body(body)
                .retrieve()
                .body(UserView.class);
    }

    /* ------------------------------------------------------------------ дневник */

    public PageView<LibraryEntryView> getLibrary(String token, String status, int page, int size) {
        try {
            PageView<LibraryEntryView> result = client.get()
                    .uri(uriBuilder -> {
                        var b = uriBuilder.path("/api/library").queryParam("page", page).queryParam("size", size);
                        if (notBlank(status)) {
                            b.queryParam("status", status);
                        }
                        return b.build();
                    })
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(new ParameterizedTypeReference<PageView<LibraryEntryView>>() {
                    });
            return result == null ? new PageView<>() : result;
        } catch (Exception ex) {
            log.warn("Не удалось загрузить дневник: {}", ex.getMessage());
            return new PageView<>();
        }
    }

    public LibraryStatsView getLibraryStats(String token) {
        try {
            LibraryStatsView stats = client.get()
                    .uri("/api/library/stats")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(LibraryStatsView.class);
            return stats == null ? new LibraryStatsView() : stats;
        } catch (Exception ex) {
            log.warn("Не удалось получить статистику: {}", ex.getMessage());
            return new LibraryStatsView();
        }
    }

    public Optional<LibraryEntryView> getLibraryEntryForContent(String token, String mediaType, Long contentId) {
        try {
            return Optional.ofNullable(client.get()
                    .uri("/api/library/by-content/{mediaType}/{id}", mediaType, contentId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(LibraryEntryView.class));
        } catch (Exception ex) {
            log.debug("Контент отсутствует в дневнике: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public LibraryEntryView addToLibrary(String token, String mediaType, Long contentId, String status,
                                         Integer season, Integer episode, String note) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("contentType", mediaType);
        body.put("contentId", contentId);
        body.put("status", status);
        body.put("currentSeason", season);
        body.put("currentEpisode", episode);
        body.put("note", note);
        return client.post()
                .uri("/api/library")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .body(body)
                .retrieve()
                .body(LibraryEntryView.class);
    }

    public LibraryEntryView updateLibraryEntry(String token, Long entryId, String mediaType, Long contentId,
                                               String status, Integer season, Integer episode, String note) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("contentType", mediaType);
        body.put("contentId", contentId);
        body.put("status", status);
        body.put("currentSeason", season);
        body.put("currentEpisode", episode);
        body.put("note", note);
        return client.put()
                .uri("/api/library/{id}", entryId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .body(body)
                .retrieve()
                .body(LibraryEntryView.class);
    }

    public LibraryEntryView updateProgress(String token, Long entryId, String status, Integer season, Integer episode) {
        return client.patch()
                .uri(uriBuilder -> {
                    var b = uriBuilder.path("/api/library/{id}/progress");
                    if (notBlank(status)) {
                        b.queryParam("status", status);
                    }
                    if (season != null) {
                        b.queryParam("season", season);
                    }
                    if (episode != null) {
                        b.queryParam("episode", episode);
                    }
                    return b.build(entryId);
                })
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .body(LibraryEntryView.class);
    }

    public void deleteLibraryEntry(String token, Long entryId) {
        client.delete()
                .uri("/api/library/{id}", entryId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .toBodilessEntity();
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
