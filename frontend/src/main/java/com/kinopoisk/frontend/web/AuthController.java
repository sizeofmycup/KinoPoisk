package com.kinopoisk.frontend.web;

import com.kinopoisk.frontend.client.GatewayClient;
import com.kinopoisk.frontend.dto.AuthResponseView;
import com.kinopoisk.frontend.session.SessionKeys;
import com.kinopoisk.frontend.session.SessionUser;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final GatewayClient gateway;
    private final JsonMapper jsonMapper;

    public AuthController(GatewayClient gateway, JsonMapper jsonMapper) {
        this.gateway = gateway;
        this.jsonMapper = jsonMapper;
    }

    @GetMapping("/login")
    public String loginPage(HttpSession session, Model model) {
        if (SessionKeys.current(session) != null) {
            return "redirect:/catalog";
        }
        model.addAttribute("user", null);
        model.addAttribute("fieldErrors", Map.of());
        model.addAttribute("currentPath", "/login");
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String username,
                        @RequestParam String password,
                        HttpSession session,
                        Model model) {
        try {
            AuthResponseView auth = gateway.login(username, password);
            session.setAttribute(SessionKeys.USER, SessionUser.from(auth.getUser(), auth.getAccessToken()));
            log.info("Пользователь {} вошёл в веб-интерфейс", username);
            return "redirect:/library";
        } catch (RestClientResponseException ex) {
            model.addAttribute("error", "Неверное имя пользователя или пароль");
            model.addAttribute("username", username);
            model.addAttribute("fieldErrors", Map.of());
            model.addAttribute("user", null);
            model.addAttribute("currentPath", "/login");
            return "login";
        } catch (Exception ex) {
            log.error("Ошибка входа", ex);
            model.addAttribute("error", "Сервис аутентификации недоступен. Попробуйте позже.");
            model.addAttribute("user", null);
            model.addAttribute("currentPath", "/login");
            return "login";
        }
    }

    @GetMapping("/register")
    public String registerPage(HttpSession session, Model model) {
        if (SessionKeys.current(session) != null) {
            return "redirect:/catalog";
        }
        model.addAttribute("user", null);
        model.addAttribute("fieldErrors", Map.of());
        model.addAttribute("currentPath", "/register");
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String username,
                           @RequestParam String email,
                           @RequestParam String password,
                           @RequestParam(required = false) String displayName,
                           HttpSession session,
                           Model model) {
        try {
            AuthResponseView auth = gateway.register(username, email, password, displayName);
            session.setAttribute(SessionKeys.USER, SessionUser.from(auth.getUser(), auth.getAccessToken()));
            log.info("Зарегистрирован пользователь {} через веб-интерфейс", username);
            return "redirect:/library";
        } catch (RestClientResponseException ex) {
            Map<String, String> fieldErrors = extractFieldErrors(ex);
            model.addAttribute("error", fieldErrors.isEmpty()
                    ? extractMessage(ex, "Не удалось зарегистрироваться")
                    : "Проверьте правильность заполнения полей формы");
            model.addAttribute("fieldErrors", fieldErrors);
            model.addAttribute("username", username);
            model.addAttribute("email", email);
            model.addAttribute("displayName", displayName);
            model.addAttribute("user", null);
            model.addAttribute("currentPath", "/register");
            return "register";
        } catch (Exception ex) {
            log.error("Ошибка регистрации", ex);
            model.addAttribute("error", "Сервис аутентификации недоступен. Попробуйте позже.");
            model.addAttribute("fieldErrors", Map.of());
            model.addAttribute("user", null);
            model.addAttribute("currentPath", "/register");
            return "register";
        }
    }

    @RequestMapping(value = "/logout", method = {RequestMethod.GET, RequestMethod.POST})
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/catalog";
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

    /**
     * Достаёт из ProblemDetail карту «поле → сообщение», чтобы показать ошибку
     * красным текстом под конкретным полем формы.
     */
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
            for (String field : List.of("username", "email", "password", "displayName")) {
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
}
