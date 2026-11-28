package com.kinopoisk.frontend.web;

import com.kinopoisk.frontend.client.GatewayClient;
import com.kinopoisk.frontend.dto.ContentCardView;
import com.kinopoisk.frontend.session.SessionKeys;
import com.kinopoisk.frontend.session.SessionUser;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ReviewPageController {

    private static final Logger log = LoggerFactory.getLogger(ReviewPageController.class);

    private final GatewayClient gateway;

    public ReviewPageController(GatewayClient gateway) {
        this.gateway = gateway;
    }

    @PostMapping("/content/{mediaType}/{contentId}/review")
    public String upsertReview(@PathVariable String mediaType,
                               @PathVariable Long contentId,
                               @RequestParam Integer rating,
                               @RequestParam(required = false) String text,
                               HttpSession session,
                               RedirectAttributes redirectAttributes) {
        SessionUser user = SessionKeys.current(session);
        if (user == null) {
            return "redirect:/login";
        }
        try {
            gateway.upsertReview(user.token(), mediaType, contentId, rating, text);
            redirectAttributes.addFlashAttribute("success", "Отзыв сохранён");
        } catch (Exception ex) {
            log.warn("Не удалось сохранить отзыв: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("error", "Не удалось сохранить отзыв");
        }
        return "redirect:" + contentUrl(mediaType, contentId);
    }

    @PostMapping("/content/{mediaType}/{contentId}/review/delete")
    public String deleteReview(@PathVariable String mediaType,
                               @PathVariable Long contentId,
                               @RequestParam Long reviewId,
                               HttpSession session,
                               RedirectAttributes redirectAttributes) {
        SessionUser user = SessionKeys.current(session);
        if (user == null) {
            return "redirect:/login";
        }
        try {
            gateway.deleteReview(user.token(), reviewId);
            redirectAttributes.addFlashAttribute("success", "Отзыв удалён");
        } catch (Exception ex) {
            log.warn("Не удалось удалить отзыв: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("error", "Не удалось удалить отзыв");
        }
        return "redirect:" + contentUrl(mediaType, contentId);
    }

    private String contentUrl(String mediaType, Long contentId) {
        return ContentCardView.MOVIE.equals(mediaType)
                ? "/movies/" + contentId
                : "/series/" + contentId;
    }
}
