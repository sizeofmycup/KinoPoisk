package com.kinopoisk.frontend.web;

import com.kinopoisk.frontend.client.GatewayClient;
import com.kinopoisk.frontend.dto.LibraryEntryView;
import com.kinopoisk.frontend.dto.LibraryStatsView;
import com.kinopoisk.frontend.dto.PageView;
import com.kinopoisk.frontend.dto.StatusLabels;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class DiaryController {

    private static final Logger log = LoggerFactory.getLogger(DiaryController.class);

    private static final int PAGE_SIZE = 10;

    private final GatewayClient gateway;

    public DiaryController(GatewayClient gateway) {
        this.gateway = gateway;
    }

    @GetMapping("/library")
    public String library(@RequestParam(required = false) String status,
                          @RequestParam(defaultValue = "0") int page,
                          Model model,
                          HttpSession session) {
        SessionUser user = SessionKeys.current(session);
        if (user == null) {
            return "redirect:/login";
        }

        int safePage = Math.max(page, 0);
        PageView<LibraryEntryView> entries = gateway.getLibrary(user.token(), status, safePage, PAGE_SIZE);
        LibraryStatsView stats = gateway.getLibraryStats(user.token());

        model.addAttribute("entries", entries);
        model.addAttribute("stats", stats);
        model.addAttribute("statusFilter", status);
        model.addAttribute("statuses", StatusLabels.all());
        model.addAttribute("user", user);
        model.addAttribute("currentPath", "/library");
        return "library";
    }

    @PostMapping("/library/add")
    public String add(@RequestParam String mediaType,
                      @RequestParam Long contentId,
                      @RequestParam(defaultValue = "PLANNED") String status,
                      @RequestParam(required = false) Integer season,
                      @RequestParam(required = false) Integer episode,
                      @RequestParam(required = false) String note,
                      @RequestParam(required = false) String returnTo,
                      HttpSession session,
                      RedirectAttributes redirectAttributes) {
        SessionUser user = SessionKeys.current(session);
        if (user == null) {
            return "redirect:/login";
        }
        try {
            LibraryEntryView existing = gateway
                    .getLibraryEntryForContent(user.token(), mediaType, contentId).orElse(null);
            if (existing == null) {
                gateway.addToLibrary(user.token(), mediaType, contentId, status, season, episode, note);
                redirectAttributes.addFlashAttribute("success", "Запись добавлена в дневник");
            } else {
                gateway.updateLibraryEntry(user.token(), existing.getId(), mediaType, contentId,
                        status, season, episode, note);
                redirectAttributes.addFlashAttribute("success", "Запись дневника обновлена");
            }
        } catch (RestClientResponseException ex) {
            log.warn("Не удалось сохранить запись дневника: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("error", extractMessage(ex, "Не удалось сохранить запись дневника"));
        } catch (Exception ex) {
            log.warn("Не удалось сохранить запись дневника: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("error", "Не удалось сохранить запись дневника");
        }
        return redirectTarget(returnTo);
    }

    @PostMapping("/library/{entryId}/progress")
    public String updateProgress(@PathVariable Long entryId,
                                 @RequestParam(required = false) String status,
                                 @RequestParam(required = false) Integer season,
                                 @RequestParam(required = false) Integer episode,
                                 @RequestParam(required = false) String returnTo,
                                 HttpSession session,
                                 RedirectAttributes redirectAttributes) {
        SessionUser user = SessionKeys.current(session);
        if (user == null) {
            return "redirect:/login";
        }
        try {
            gateway.updateProgress(user.token(), entryId, status, season, episode);
            redirectAttributes.addFlashAttribute("success", "Прогресс обновлён");
        } catch (RestClientResponseException ex) {
            log.warn("Не удалось обновить прогресс: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("error", extractMessage(ex, "Не удалось обновить прогресс"));
        } catch (Exception ex) {
            log.warn("Не удалось обновить прогресс: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("error", "Не удалось обновить прогресс");
        }
        return redirectTarget(returnTo);
    }

    @PostMapping("/library/{entryId}/delete")
    public String delete(@PathVariable Long entryId,
                         @RequestParam(required = false) String returnTo,
                         HttpSession session,
                         RedirectAttributes redirectAttributes) {
        SessionUser user = SessionKeys.current(session);
        if (user == null) {
            return "redirect:/login";
        }
        try {
            gateway.deleteLibraryEntry(user.token(), entryId);
            redirectAttributes.addFlashAttribute("success", "Запись удалена из дневника");
        } catch (Exception ex) {
            log.warn("Не удалось удалить запись: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("error", "Не удалось удалить запись");
        }
        return redirectTarget(returnTo);
    }

    private String extractMessage(RestClientResponseException ex, String fallback) {
        String body = ex.getResponseBodyAsString();
        if (body == null || body.isBlank()) {
            return fallback;
        }
        int start = body.indexOf("\"detail\"");
        if (start < 0) {
            return fallback;
        }
        int colon = body.indexOf(':', start);
        int quoteStart = body.indexOf('"', colon);
        if (quoteStart < 0) {
            return fallback;
        }
        int quoteEnd = body.indexOf('"', quoteStart + 1);
        if (quoteEnd < 0) {
            return fallback;
        }
        String detail = body.substring(quoteStart + 1, quoteEnd);
        return detail.isBlank() ? fallback : detail;
    }

    private String redirectTarget(String returnTo) {
        if (returnTo == null || returnTo.isBlank()
                || !returnTo.startsWith("/")
                || returnTo.startsWith("//")
                || returnTo.startsWith("/\\")) {
            return "redirect:/library";
        }
        return "redirect:" + returnTo;
    }
}
