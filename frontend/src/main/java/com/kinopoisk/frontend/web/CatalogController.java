package com.kinopoisk.frontend.web;

import com.kinopoisk.frontend.client.GatewayClient;
import com.kinopoisk.frontend.dto.ContentCardView;
import com.kinopoisk.frontend.dto.ContentPageView;
import com.kinopoisk.frontend.dto.FilterOptionsView;
import com.kinopoisk.frontend.dto.LibraryEntryView;
import com.kinopoisk.frontend.dto.PageView;
import com.kinopoisk.frontend.dto.RatingView;
import com.kinopoisk.frontend.session.SessionKeys;
import com.kinopoisk.frontend.session.SessionUser;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Controller
public class CatalogController {

    private static final int PAGE_SIZE = 12;

    private final GatewayClient gateway;

    public CatalogController(GatewayClient gateway) {
        this.gateway = gateway;
    }

    @GetMapping({"/", "/catalog"})
    public String catalog(@RequestParam(required = false) String type,
                          @RequestParam(required = false) String q,
                          @RequestParam(required = false) String genre,
                          @RequestParam(required = false) String country,
                          @RequestParam(required = false) String status,
                          @RequestParam(required = false) Integer yearFrom,
                          @RequestParam(required = false) Integer yearTo,
                          @RequestParam(defaultValue = "0") int page,
                          @RequestParam(required = false) String sort,
                          Model model,
                          HttpSession session) {
        String mediaType = normalizeType(type);
        int safePage = Math.max(page, 0);

        ContentPageView items = gateway.searchCatalog(mediaType, q, genre, country, status,
                yearFrom, yearTo, safePage, PAGE_SIZE, sort);
        appendRatings(items);

        FilterOptionsView filters = gateway.getCatalogFilterOptions(mediaType);

        SessionUser user = SessionKeys.current(session);
        Map<String, LibraryEntryView> libraryByContent = new HashMap<>();
        if (user != null) {
            PageView<LibraryEntryView> entries = gateway.getLibrary(user.token(), null, 0, 200);
            if (entries != null && entries.getContent() != null) {
                entries.getContent()
                        .forEach(entry -> libraryByContent.put(entryKey(entry.getContentType(), entry.getContentId()), entry));
            }
        }

        model.addAttribute("mediaType", mediaType);
        model.addAttribute("items", items);
        model.addAttribute("filters", filters);
        model.addAttribute("user", user);
        model.addAttribute("libraryByContent", libraryByContent);
        model.addAttribute("q", q);
        model.addAttribute("genre", genre);
        model.addAttribute("country", country);
        model.addAttribute("statusFilter", status);
        model.addAttribute("yearFrom", yearFrom);
        model.addAttribute("yearTo", yearTo);
        model.addAttribute("sort", sort);
        model.addAttribute("currentPath", "/catalog");
        return "catalog";
    }

    /**
     * Единая страница отказа в доступе: сюда перенаправляются проверки ролей
     * из административных разделов.
     */
    @GetMapping("/access-denied")
    public String accessDenied(@RequestParam(required = false) String message,
                               Model model,
                               HttpSession session) {
        model.addAttribute("user", SessionKeys.current(session));
        model.addAttribute("currentPath", "/access-denied");
        if (message != null && !message.isBlank()) {
            model.addAttribute("message", message);
        }
        return "access-denied";
    }

    /**
     * В одной выдаче могут быть и сериалы, и фильмы, поэтому оценки запрашиваются
     * отдельно по каждому типу и раздаются карточкам по их собственному mediaType.
     */
    private void appendRatings(ContentPageView items) {
        Map<Long, RatingView> seriesRatings = ratingsFor(items, ContentCardView.SERIES);
        Map<Long, RatingView> movieRatings = ratingsFor(items, ContentCardView.MOVIE);
        items.getContent().forEach(item -> item.setRating(
                ContentCardView.MOVIE.equals(item.getMediaType())
                        ? movieRatings.get(item.getId())
                        : seriesRatings.get(item.getId())));
    }

    private Map<Long, RatingView> ratingsFor(ContentPageView items, String mediaType) {
        List<Long> ids = items.getContent().stream()
                .filter(item -> mediaType.equals(item.getMediaType()))
                .map(ContentCardView::getId)
                .toList();
        return ids.isEmpty() ? Map.of() : gateway.getRatings(mediaType, ids);
    }

    private String normalizeType(String type) {
        if (type == null || type.isBlank()) {
            return ContentCardView.ALL;
        }
        String value = type.trim().toUpperCase(Locale.ROOT);
        return switch (value) {
            case ContentCardView.SERIES, ContentCardView.MOVIE -> value;
            default -> ContentCardView.ALL;
        };
    }

    private String entryKey(String mediaType, Long contentId) {
        return mediaType + ":" + contentId;
    }
}
