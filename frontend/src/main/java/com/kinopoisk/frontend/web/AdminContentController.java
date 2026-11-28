package com.kinopoisk.frontend.web;

import com.kinopoisk.frontend.client.GatewayClient;
import com.kinopoisk.frontend.dto.ContentCardView;
import com.kinopoisk.frontend.dto.ContentCreatedView;
import com.kinopoisk.frontend.session.SessionKeys;
import com.kinopoisk.frontend.session.SessionUser;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Административные страницы: создание, редактирование и удаление сериалов и фильмов.
 * Обложку можно не задавать, загрузить файлом или указать ссылкой на картинку.
 */
@Controller
@RequestMapping("/admin/content")
public class AdminContentController {

    private static final Logger log = LoggerFactory.getLogger(AdminContentController.class);

    private static final String SERIES = "SERIES";
    private static final String MOVIE = "MOVIE";
    private static final String ADMIN_ROLE = "ADMIN";
    private static final String SERIES_KIND = "series";
    private static final String MOVIE_KIND = "movie";

    private static final List<String> SERIES_STATUSES = List.of("Идёт", "Завершён");
    private static final List<String> MOVIE_STATUSES = List.of("Вышел");

    private static final long MAX_POSTER_SIZE = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_POSTER_TYPES = Set.of(
            "image/png", "image/jpeg", "image/gif", "image/webp", "image/svg+xml");

    private static final List<String> FIELD_NAMES = List.of(
            "title", "originalTitle", "description", "releaseYear", "endYear", "country",
            "status", "seasonsCount", "episodesCount", "episodeDuration", "durationMinutes",
            "genres", "posterUrl", "posterFile");

    private final GatewayClient gateway;
    private final JsonMapper jsonMapper;

    public AdminContentController(GatewayClient gateway, JsonMapper jsonMapper) {
        this.gateway = gateway;
        this.jsonMapper = jsonMapper;
    }

    @GetMapping("/new")
    public String form(@RequestParam(required = false) String type,
                       Model model,
                       HttpSession session) {
        SessionUser user = SessionKeys.current(session);
        String denied = requireAdmin(user);
        if (denied != null) {
            return denied;
        }
        String mediaType = normalizeType(type);
        Map<String, String> form = new LinkedHashMap<>();
        form.put("status", defaultStatus(mediaType));
        form.put("posterMode", "none");
        return renderForm(mediaType, form, Map.of(), null, false, null, null,
                false, model, user);
    }

    @GetMapping("/{kind}/{id}/edit")
    public String editForm(@PathVariable String kind,
                           @PathVariable Long id,
                           Model model,
                           HttpSession session) {
        SessionUser user = SessionKeys.current(session);
        String denied = requireAdmin(user);
        if (denied != null) {
            return denied;
        }
        String normalizedKind = normalizeKind(kind);
        String mediaType = SERIES_KIND.equals(normalizedKind) ? SERIES : MOVIE;
        Optional<ContentCardView> content = load(normalizedKind, id);
        if (content.isEmpty()) {
            model.addAttribute("user", user);
            model.addAttribute("currentPath", "/catalog");
            model.addAttribute("message", "Тайтл не найден: возможно, он уже удалён.");
            return "not-found";
        }
        ContentCardView item = content.get();
        model.addAttribute("posterVersion", item.getPosterVersion());
        Map<String, String> form = formFromContent(item);
        boolean hasPoster = item.getPosterVersion() != null && !item.getPosterVersion().isBlank();
        form.put("posterMode", hasPoster ? "keep" : "none");
        return renderForm(mediaType, form, Map.of(), null, true, id, normalizedKind,
                hasPoster, model, user);
    }

    @PostMapping("/new")
    public String create(@RequestParam(defaultValue = "SERIES") String type,
                         @RequestParam(required = false) String title,
                         @RequestParam(required = false) String originalTitle,
                         @RequestParam(required = false) String description,
                         @RequestParam(required = false) String releaseYear,
                         @RequestParam(required = false) String endYear,
                         @RequestParam(required = false) String country,
                         @RequestParam(required = false) String status,
                         @RequestParam(required = false) String seasonsCount,
                         @RequestParam(required = false) String episodesCount,
                         @RequestParam(required = false) String episodeDuration,
                         @RequestParam(required = false) String durationMinutes,
                         @RequestParam(required = false) String genres,
                         @RequestParam(defaultValue = "none") String posterMode,
                         @RequestParam(required = false) String posterUrl,
                         @RequestParam(required = false) MultipartFile posterFile,
                         Model model,
                         HttpSession session,
                         RedirectAttributes redirectAttributes) {
        SessionUser user = SessionKeys.current(session);
        String denied = requireAdmin(user);
        if (denied != null) {
            return denied;
        }

        String mediaType = normalizeType(type);
        boolean series = SERIES.equals(mediaType);
        Map<String, String> form = collectForm(title, originalTitle, description, releaseYear,
                endYear, country, status, seasonsCount, episodesCount, episodeDuration,
                durationMinutes, genres, posterMode, posterUrl);

        Validated validated = validate(mediaType, form, posterFile);
        if (!validated.errors().isEmpty()) {
            return renderForm(mediaType, form, validated.errors(),
                    "Проверьте правильность заполнения полей формы", false, null, null,
                    false, model, user);
        }

        ContentCreatedView created;
        try {
            created = series
                    ? gateway.createSeries(user.token(), buildBody(mediaType, validated, true))
                    : gateway.createMovie(user.token(), buildBody(mediaType, validated, true));
        } catch (RestClientResponseException ex) {
            return renderRemoteError(mediaType, form, ex, false, null, null, false, model, user);
        } catch (Exception ex) {
            log.error("Ошибка создания тайтла", ex);
            return renderForm(mediaType, form, Map.of(),
                    "Сервис каталога недоступен. Попробуйте позже.", false, null, null,
                    false, model, user);
        }

        if (created == null || created.getId() == null) {
            return renderForm(mediaType, form, Map.of(),
                    "Сервис каталога вернул некорректный ответ", false, null, null,
                    false, model, user);
        }

        Long contentId = created.getId();
        String kind = series ? SERIES_KIND : MOVIE_KIND;
        String detailUrl = detailUrl(kind, contentId);

        if ("file".equals(validated.posterMode())) {
            String uploadError = uploadPosterFile(user.token(), kind, contentId, posterFile);
            if (uploadError != null) {
                redirectAttributes.addFlashAttribute("error", uploadError);
                return "redirect:" + detailUrl;
            }
        }

        log.info("Администратор {} создал {} id={}", user.username(), kind, contentId);
        redirectAttributes.addFlashAttribute("success",
                series ? "Сериал добавлен в каталог" : "Фильм добавлен в каталог");
        return "redirect:" + detailUrl;
    }

    @PostMapping("/{kind}/{id}/edit")
    public String edit(@PathVariable String kind,
                       @PathVariable Long id,
                       @RequestParam(required = false) String title,
                       @RequestParam(required = false) String originalTitle,
                       @RequestParam(required = false) String description,
                       @RequestParam(required = false) String releaseYear,
                       @RequestParam(required = false) String endYear,
                       @RequestParam(required = false) String country,
                       @RequestParam(required = false) String status,
                       @RequestParam(required = false) String seasonsCount,
                       @RequestParam(required = false) String episodesCount,
                       @RequestParam(required = false) String episodeDuration,
                       @RequestParam(required = false) String durationMinutes,
                       @RequestParam(required = false) String genres,
                       @RequestParam(defaultValue = "keep") String posterMode,
                       @RequestParam(required = false) String posterUrl,
                       @RequestParam(required = false) MultipartFile posterFile,
                       Model model,
                       HttpSession session,
                       RedirectAttributes redirectAttributes) {
        SessionUser user = SessionKeys.current(session);
        String denied = requireAdmin(user);
        if (denied != null) {
            return denied;
        }

        String normalizedKind = normalizeKind(kind);
        String mediaType = SERIES_KIND.equals(normalizedKind) ? SERIES : MOVIE;
        boolean series = SERIES.equals(mediaType);
        Optional<ContentCardView> content = load(normalizedKind, id);
        if (content.isEmpty()) {
            model.addAttribute("user", user);
            model.addAttribute("currentPath", "/catalog");
            model.addAttribute("message", "Тайтл не найден: возможно, он уже удалён.");
            return "not-found";
        }
        boolean hasPoster = content.get().getPosterVersion() != null
                && !content.get().getPosterVersion().isBlank();
        model.addAttribute("posterVersion", content.get().getPosterVersion());

        Map<String, String> form = collectForm(title, originalTitle, description, releaseYear,
                endYear, country, status, seasonsCount, episodesCount, episodeDuration,
                durationMinutes, genres, posterMode, posterUrl);

        Validated validated = validate(mediaType, form, posterFile);
        if (!validated.errors().isEmpty()) {
            return renderForm(mediaType, form, validated.errors(),
                    "Проверьте правильность заполнения полей формы", true, id, normalizedKind,
                    hasPoster, model, user);
        }

        try {
            if (series) {
                gateway.updateSeries(user.token(), id, buildBody(mediaType, validated, false));
            } else {
                gateway.updateMovie(user.token(), id, buildBody(mediaType, validated, false));
            }
        } catch (RestClientResponseException ex) {
            return renderRemoteError(mediaType, form, ex, true, id, normalizedKind, hasPoster,
                    model, user);
        } catch (Exception ex) {
            log.error("Ошибка обновления тайтла {} id={}", normalizedKind, id, ex);
            return renderForm(mediaType, form, Map.of(),
                    "Сервис каталога недоступен. Попробуйте позже.", true, id, normalizedKind,
                    hasPoster, model, user);
        }

        String posterError = applyPosterChange(user.token(), normalizedKind, id,
                validated.posterMode(), posterUrl, posterFile);

        log.info("Администратор {} обновил {} id={}", user.username(), normalizedKind, id);
        redirectAttributes.addFlashAttribute("success",
                series ? "Изменения сериала сохранены" : "Изменения фильма сохранены");
        if (posterError != null) {
            redirectAttributes.addFlashAttribute("error", posterError);
        }
        return "redirect:" + detailUrl(normalizedKind, id);
    }

    @PostMapping("/{kind}/{id}/delete")
    public String delete(@PathVariable String kind,
                         @PathVariable Long id,
                         HttpSession session,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        SessionUser user = SessionKeys.current(session);
        String denied = requireAdmin(user);
        if (denied != null) {
            return denied;
        }
        String normalizedKind = normalizeKind(kind);
        try {
            gateway.deleteContent(user.token(), normalizedKind, id);
        } catch (RestClientResponseException ex) {
            log.warn("Не удалось удалить {} id={}: HTTP {}", normalizedKind, id, ex.getStatusCode().value());
            redirectAttributes.addFlashAttribute("error",
                    extractMessage(ex, "Не удалось удалить тайтл"));
            return "redirect:" + detailUrl(normalizedKind, id);
        } catch (Exception ex) {
            log.error("Ошибка удаления {} id={}", normalizedKind, id, ex);
            model.addAttribute("user", user);
            model.addAttribute("currentPath", "/catalog");
            model.addAttribute("message", "Сервис каталога недоступен. Попробуйте позже.");
            return "not-found";
        }

        log.info("Администратор {} удалил {} id={}", user.username(), normalizedKind, id);
        redirectAttributes.addFlashAttribute("success",
                MOVIE_KIND.equals(normalizedKind) ? "Фильм удалён из каталога" : "Сериал удалён из каталога");
        return "redirect:/catalog";
    }

    /* --------------------------------------------------------------- рендеринг формы */

    private String renderForm(String mediaType,
                              Map<String, String> form,
                              Map<String, String> fieldErrors,
                              String error,
                              boolean editing,
                              Long contentId,
                              String kind,
                              boolean hasPoster,
                              Model model,
                              SessionUser user) {
        model.addAttribute("type", mediaType);
        model.addAttribute("form", form);
        model.addAttribute("fieldErrors", fieldErrors);
        if (error != null) {
            model.addAttribute("error", error);
        }
        model.addAttribute("seriesStatuses", SERIES_STATUSES);
        model.addAttribute("movieStatuses", MOVIE_STATUSES);
        model.addAttribute("editing", editing);
        model.addAttribute("contentId", contentId);
        model.addAttribute("kind", kind);
        model.addAttribute("hasPoster", hasPoster);
        model.addAttribute("user", user);
        model.addAttribute("currentPath", "/admin/content");
        return "admin-content-form";
    }

    private String renderRemoteError(String mediaType, Map<String, String> form,
                                     RestClientResponseException ex,
                                     boolean editing, Long contentId, String kind,
                                     boolean hasPoster, Model model, SessionUser user) {
        Map<String, String> remoteErrors = extractFieldErrors(ex);
        log.warn("Сервис каталога отклонил запрос: HTTP {}", ex.getStatusCode().value());
        return renderForm(mediaType, form, remoteErrors,
                remoteErrors.isEmpty()
                        ? extractMessage(ex, "Не удалось сохранить тайтл")
                        : "Сервис каталога отклонил данные: проверьте поля формы",
                editing, contentId, kind, hasPoster, model, user);
    }

    /* --------------------------------------------------------------- обложки */

    private String applyPosterChange(String token, String kind, Long id, String mode,
                                     String posterUrl, MultipartFile file) {
        try {
            if ("file".equals(mode)) {
                return uploadPosterFile(token, kind, id, file);
            }
            if ("url".equals(mode)) {
                gateway.uploadPosterFromUrl(token, kind, id, posterUrl);
                return null;
            }
            if ("none".equals(mode)) {
                gateway.deletePoster(token, kind, id);
            }
            return null;
        } catch (Exception ex) {
            log.warn("Не удалось обновить обложку {} id={}: {}", kind, id, ex.getMessage());
            return "Данные сохранены, но обложку обновить не удалось.";
        }
    }

    private String uploadPosterFile(String token, String kind, Long id, MultipartFile file) {
        try {
            byte[] data = file.getBytes();
            gateway.uploadPoster(token, kind, id, data, file.getOriginalFilename(), file.getContentType());
            return null;
        } catch (IOException ex) {
            log.error("Не удалось прочитать файл обложки", ex);
            return "Тайтл сохранён, но файл обложки прочитать не удалось.";
        } catch (Exception ex) {
            log.warn("Не удалось загрузить обложку {} id={}: {}", kind, id, ex.getMessage());
            return "Тайтл сохранён, но обложку загрузить не удалось. Показана обложка-заглушка.";
        }
    }

    /* --------------------------------------------------------------- валидация */

    private Map<String, String> collectForm(String title, String originalTitle, String description,
                                            String releaseYear, String endYear, String country,
                                            String status, String seasonsCount, String episodesCount,
                                            String episodeDuration, String durationMinutes,
                                            String genres, String posterMode, String posterUrl) {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("title", title);
        form.put("originalTitle", originalTitle);
        form.put("description", description);
        form.put("releaseYear", releaseYear);
        form.put("endYear", endYear);
        form.put("country", country);
        form.put("status", status);
        form.put("seasonsCount", seasonsCount);
        form.put("episodesCount", episodesCount);
        form.put("episodeDuration", episodeDuration);
        form.put("durationMinutes", durationMinutes);
        form.put("genres", genres);
        form.put("posterMode", posterMode);
        form.put("posterUrl", posterUrl);
        return form;
    }

    private Map<String, String> formFromContent(ContentCardView item) {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("title", item.getTitle());
        form.put("originalTitle", item.getOriginalTitle());
        form.put("description", item.getDescription());
        form.put("releaseYear", item.getReleaseYear() == null ? null : String.valueOf(item.getReleaseYear()));
        form.put("endYear", item.getEndYear() == null ? null : String.valueOf(item.getEndYear()));
        form.put("country", item.getCountry());
        form.put("status", item.getStatus());
        form.put("seasonsCount", item.getSeasonsCount() == null ? null : String.valueOf(item.getSeasonsCount()));
        form.put("episodesCount", item.getEpisodesCount() == null ? null : String.valueOf(item.getEpisodesCount()));
        form.put("episodeDuration", item.getEpisodeDuration() == null ? null : String.valueOf(item.getEpisodeDuration()));
        form.put("durationMinutes", item.getDurationMinutes() == null ? null : String.valueOf(item.getDurationMinutes()));
        form.put("genres", item.getGenres() == null ? null : String.join(", ", item.getGenres()));
        form.put("posterUrl", null);
        return form;
    }

    private Validated validate(String mediaType, Map<String, String> form, MultipartFile posterFile) {
        boolean series = SERIES.equals(mediaType);
        Map<String, String> errors = new LinkedHashMap<>();

        String cleanTitle = trimToNull(form.get("title"));
        if (cleanTitle == null) {
            errors.put("title", "Укажите название");
        } else if (cleanTitle.length() > 200) {
            errors.put("title", "Название не должно превышать 200 символов");
        }

        String description = trimToNull(form.get("description"));
        if (description != null && description.length() > 2000) {
            errors.put("description", "Описание не должно превышать 2000 символов");
        }

        Integer release = parseInteger(form.get("releaseYear"));
        if (trimToNull(form.get("releaseYear")) == null) {
            errors.put("releaseYear", "Укажите год выпуска");
        } else if (release == null) {
            errors.put("releaseYear", "Год выпуска должен быть числом");
        } else if (release < 1888 || release > 2100) {
            errors.put("releaseYear", "Год выпуска должен быть между 1888 и 2100");
        }

        Integer end = null;
        Integer seasons = null;
        Integer episodes = null;
        Integer episodeMinutes = null;
        Integer duration = null;
        String statusValue;

        if (series) {
            if (trimToNull(form.get("endYear")) != null) {
                end = parseInteger(form.get("endYear"));
                if (end == null) {
                    errors.put("endYear", "Год окончания должен быть числом");
                } else if (end < 1888 || end > 2100) {
                    errors.put("endYear", "Год окончания должен быть между 1888 и 2100");
                } else if (release != null && end < release) {
                    errors.put("endYear", "Год окончания не может быть раньше года выпуска");
                }
            }

            seasons = parseInteger(form.get("seasonsCount"));
            if (trimToNull(form.get("seasonsCount")) == null) {
                errors.put("seasonsCount", "Укажите количество сезонов");
            } else if (seasons == null) {
                errors.put("seasonsCount", "Количество сезонов должно быть числом");
            } else if (seasons < 1 || seasons > 100) {
                errors.put("seasonsCount", "Количество сезонов должно быть от 1 до 100");
            }

            episodes = parseInteger(form.get("episodesCount"));
            if (trimToNull(form.get("episodesCount")) == null) {
                errors.put("episodesCount", "Укажите количество серий");
            } else if (episodes == null) {
                errors.put("episodesCount", "Количество серий должно быть числом");
            } else if (episodes < 1 || episodes > 10000) {
                errors.put("episodesCount", "Количество серий должно быть от 1 до 10000");
            }

            if (trimToNull(form.get("episodeDuration")) != null) {
                episodeMinutes = parseInteger(form.get("episodeDuration"));
                if (episodeMinutes == null) {
                    errors.put("episodeDuration", "Длительность серии должна быть числом");
                } else if (episodeMinutes < 1 || episodeMinutes > 300) {
                    errors.put("episodeDuration", "Длительность серии должна быть от 1 до 300 минут");
                }
            }

            String status = trimToNull(form.get("status"));
            statusValue = status == null ? SERIES_STATUSES.get(0) : status;
            if (!SERIES_STATUSES.contains(statusValue)) {
                errors.put("status", "Выберите статус сериала");
            }
        } else {
            duration = parseInteger(form.get("durationMinutes"));
            if (trimToNull(form.get("durationMinutes")) == null) {
                errors.put("durationMinutes", "Укажите длительность фильма");
            } else if (duration == null) {
                errors.put("durationMinutes", "Длительность должна быть числом");
            } else if (duration < 1 || duration > 600) {
                errors.put("durationMinutes", "Длительность должна быть от 1 до 600 минут");
            }
            String status = trimToNull(form.get("status"));
            statusValue = status == null ? MOVIE_STATUSES.get(0) : status;
            if (!MOVIE_STATUSES.contains(statusValue)) {
                errors.put("status", "Выберите статус фильма");
            }
        }

        List<String> genreList = parseGenres(form.get("genres"));
        if (genreList.isEmpty()) {
            errors.put("genres", "Укажите хотя бы один жанр (через запятую)");
        } else if (genreList.size() > 20) {
            errors.put("genres", "Слишком много жанров (не больше 20)");
        } else if (genreList.stream().anyMatch(genre -> genre.length() > 40)) {
            errors.put("genres", "Каждый жанр не должен превышать 40 символов");
        }

        String mode = normalizePosterMode(form.get("posterMode"));
        String url = trimToNull(form.get("posterUrl"));
        if ("file".equals(mode)) {
            if (posterFile == null || posterFile.isEmpty()) {
                errors.put("posterFile", "Выберите файл обложки");
            } else if (posterFile.getSize() > MAX_POSTER_SIZE) {
                errors.put("posterFile", "Размер обложки не должен превышать 5 МБ");
            } else if (posterFile.getContentType() != null
                    && !ALLOWED_POSTER_TYPES.contains(posterFile.getContentType())) {
                errors.put("posterFile", "Поддерживаются PNG, JPEG, GIF, WebP и SVG");
            }
        } else if ("url".equals(mode)) {
            if (url == null) {
                errors.put("posterUrl", "Укажите ссылку на картинку");
            } else if (!url.startsWith("http://") && !url.startsWith("https://")) {
                errors.put("posterUrl", "Ссылка должна начинаться с http:// или https://");
            }
        }

        return new Validated(cleanTitle, trimToNull(form.get("originalTitle")), description,
                release, end, trimToNull(form.get("country")), statusValue,
                seasons, episodes, episodeMinutes, duration, genreList, mode, url, errors);
    }

    private Map<String, Object> buildBody(String mediaType, Validated validated, boolean includePosterUrl) {
        boolean series = SERIES.equals(mediaType);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", validated.title());
        body.put("originalTitle", validated.originalTitle());
        body.put("description", validated.description());
        body.put("releaseYear", validated.releaseYear());
        body.put("country", validated.country());
        body.put("status", validated.status());
        body.put("genres", validated.genres());
        if (series) {
            body.put("endYear", validated.endYear());
            body.put("seasonsCount", validated.seasonsCount());
            body.put("episodesCount", validated.episodesCount());
            body.put("episodeDuration", validated.episodeDuration());
        } else {
            body.put("durationMinutes", validated.durationMinutes());
        }
        if (includePosterUrl && "url".equals(validated.posterMode())) {
            body.put("posterUrl", validated.posterUrl());
        }
        return body;
    }

    /* --------------------------------------------------------------- вспомогательное */

    private String requireAdmin(SessionUser user) {
        if (user == null) {
            return "redirect:/login";
        }
        if (!ADMIN_ROLE.equalsIgnoreCase(user.role())) {
            return "redirect:/access-denied?message=" + java.net.URLEncoder.encode(
                    "Раздел доступен только администраторам", java.nio.charset.StandardCharsets.UTF_8);
        }
        return null;
    }

    private Optional<ContentCardView> load(String kind, Long id) {
        return MOVIE_KIND.equals(kind) ? gateway.getMovie(id) : gateway.getSeries(id);
    }

    private String detailUrl(String kind, Long id) {
        return MOVIE_KIND.equals(kind) ? "/movies/" + id : "/series/" + id;
    }

    private String normalizeType(String type) {
        return type != null && MOVIE.equalsIgnoreCase(type.trim()) ? MOVIE : SERIES;
    }

    private String normalizeKind(String kind) {
        return MOVIE_KIND.equalsIgnoreCase(kind == null ? "" : kind.trim()) ? MOVIE_KIND : SERIES_KIND;
    }

    private String normalizePosterMode(String mode) {
        String value = mode == null ? "none" : mode.trim().toLowerCase(Locale.ROOT);
        return switch (value) {
            case "file", "url", "keep", "none" -> value;
            default -> "none";
        };
    }

    private String defaultStatus(String mediaType) {
        return SERIES.equals(mediaType) ? SERIES_STATUSES.get(0) : MOVIE_STATUSES.get(0);
    }

    private Integer parseInteger(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private List<String> parseGenres(String value) {
        if (value == null) {
            return List.of();
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String part : value.split(",")) {
            String genre = part.trim();
            if (!genre.isEmpty()) {
                unique.add(genre);
            }
        }
        return new ArrayList<>(unique);
    }

    private String trimToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private Map<String, String> extractFieldErrors(RestClientResponseException ex) {
        String body = ex.getResponseBodyAsString();
        if (body == null || body.isBlank()) {
            return Map.of();
        }
        try {
            JsonNode payload = jsonMapper.readTree(body);
            JsonNode fields = payload.get("fields");
            if (fields == null || !fields.isObject()) {
                return Map.of();
            }
            Map<String, String> result = new LinkedHashMap<>();
            for (String field : FIELD_NAMES) {
                JsonNode value = fields.get(field);
                if (value != null && value.isTextual() && !value.asString().isBlank()) {
                    result.put(field, value.asString());
                }
            }
            return result;
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    private String extractMessage(RestClientResponseException ex, String fallback) {
        String body = ex.getResponseBodyAsString();
        if (body == null || body.isBlank()) {
            return fallback;
        }
        try {
            JsonNode payload = jsonMapper.readTree(body);
            for (String field : List.of("detail", "message")) {
                JsonNode value = payload.get(field);
                if (value != null && value.isTextual() && !value.asString().isBlank()) {
                    return value.asString();
                }
            }
        } catch (Exception ignored) {
            return fallback;
        }
        return fallback;
    }

    private record Validated(String title, String originalTitle, String description,
                             Integer releaseYear, Integer endYear, String country, String status,
                             Integer seasonsCount, Integer episodesCount, Integer episodeDuration,
                             Integer durationMinutes, List<String> genres, String posterMode,
                             String posterUrl, Map<String, String> errors) {
    }
}
