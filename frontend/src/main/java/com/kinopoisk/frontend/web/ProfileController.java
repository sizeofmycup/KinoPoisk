package com.kinopoisk.frontend.web;

import com.kinopoisk.frontend.client.GatewayClient;
import com.kinopoisk.frontend.dto.UserView;
import com.kinopoisk.frontend.session.SessionKeys;
import com.kinopoisk.frontend.session.SessionUser;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Optional;

@Controller
public class ProfileController {

    private static final Logger log = LoggerFactory.getLogger(ProfileController.class);

    private final GatewayClient gateway;

    public ProfileController(GatewayClient gateway) {
        this.gateway = gateway;
    }

    @GetMapping("/profile")
    public String profile(HttpSession session, Model model) {
        SessionUser user = SessionKeys.current(session);
        if (user == null) {
            return "redirect:/login";
        }

        Optional<UserView> fresh = gateway.getCurrentUser(user.token());
        fresh.ifPresent(view -> session.setAttribute(SessionKeys.USER, SessionUser.from(view, user.token())));

        model.addAttribute("user", SessionKeys.current(session));
        model.addAttribute("profile", fresh.orElse(null));
        model.addAttribute("currentPath", "/profile");
        return "profile";
    }

    @PostMapping("/profile")
    public String updateProfile(@RequestParam(required = false) String displayName,
                                @RequestParam(required = false) String bio,
                                @RequestParam(required = false) String email,
                                HttpSession session,
                                RedirectAttributes redirectAttributes) {
        SessionUser user = SessionKeys.current(session);
        if (user == null) {
            return "redirect:/login";
        }
        try {
            UserView updated = gateway.updateProfile(user.token(), displayName, bio, email);
            session.setAttribute(SessionKeys.USER, SessionUser.from(updated, user.token()));
            redirectAttributes.addFlashAttribute("success", "Профиль обновлён");
        } catch (Exception ex) {
            log.warn("Не удалось обновить профиль: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("error", "Не удалось обновить профиль");
        }
        return "redirect:/profile";
    }
}
