package com.kinopoisk.frontend.web;

import com.kinopoisk.frontend.client.GatewayClient;
import com.kinopoisk.frontend.dto.ContentCardView;
import com.kinopoisk.frontend.dto.LibraryEntryView;
import com.kinopoisk.frontend.dto.PageView;
import com.kinopoisk.frontend.dto.RatingView;
import com.kinopoisk.frontend.dto.ReviewView;
import com.kinopoisk.frontend.dto.StatusLabels;
import com.kinopoisk.frontend.session.SessionKeys;
import com.kinopoisk.frontend.session.SessionUser;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Optional;

@Controller
public class ContentController {

    private static final int REVIEWS_PAGE_SIZE = 10;

    private final GatewayClient gateway;

    public ContentController(GatewayClient gateway) {
        this.gateway = gateway;
    }

    @GetMapping("/series/{id}")
    public String seriesPage(@PathVariable Long id, Model model, HttpSession session) {
        return render(ContentCardView.SERIES, id, model, session);
    }

    @GetMapping("/movies/{id}")
    public String moviePage(@PathVariable Long id, Model model, HttpSession session) {
        return render(ContentCardView.MOVIE, id, model, session);
    }

    private String render(String mediaType, Long id, Model model, HttpSession session) {
        boolean movies = ContentCardView.MOVIE.equals(mediaType);
        Optional<ContentCardView> contentOpt = movies
                ? gateway.getMovie(id)
                : gateway.getSeries(id);

        if (contentOpt.isEmpty()) {
            model.addAttribute("user", SessionKeys.current(session));
            model.addAttribute("currentPath", "/catalog");
            model.addAttribute("message", movies
                    ? "Фильм не найден или каталог недоступен"
                    : "Сериал не найден или каталог недоступен");
            return "not-found";
        }

        ContentCardView content = contentOpt.get();
        RatingView rating = gateway.getRating(mediaType, id).orElse(null);
        content.setRating(rating);

        PageView<ReviewView> reviews = gateway.getReviews(mediaType, id, 0, REVIEWS_PAGE_SIZE);

        SessionUser user = SessionKeys.current(session);
        LibraryEntryView libraryEntry = null;
        ReviewView myReview = null;
        if (user != null) {
            libraryEntry = gateway.getLibraryEntryForContent(user.token(), mediaType, id).orElse(null);
            myReview = gateway.getMyReview(user.token(), mediaType, id).orElse(null);
        }

        model.addAttribute("item", content);
        model.addAttribute("contentId", id);
        model.addAttribute("mediaType", mediaType);
        model.addAttribute("rating", rating);
        model.addAttribute("reviews", reviews);
        model.addAttribute("libraryEntry", libraryEntry);
        model.addAttribute("myReview", myReview);
        model.addAttribute("user", user);
        model.addAttribute("statuses", StatusLabels.all());
        model.addAttribute("currentPath", "/catalog");
        return "content-detail";
    }
}
