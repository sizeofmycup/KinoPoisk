package com.kinopoisk.frontend.web;

import com.kinopoisk.frontend.session.SessionKeys;
import com.kinopoisk.frontend.session.SessionUser;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Мониторинг сервисов доступен только пользователям с ролью ADMIN.
 */
@Controller
public class StatusController {

    public static final String ADMIN_ROLE = "ADMIN";

    private final ServiceStatusProbe probe;
    private final ProbeTargetsRegistry targetsRegistry;

    public StatusController(ServiceStatusProbe probe, ProbeTargetsRegistry targetsRegistry) {
        this.probe = probe;
        this.targetsRegistry = targetsRegistry;
    }

    @GetMapping("/status")
    public String status(Model model, HttpSession session) {
        SessionUser user = SessionKeys.current(session);
        if (!isAdmin(user)) {
            model.addAttribute("user", user);
            model.addAttribute("currentPath", "/status");
            model.addAttribute("message", "Раздел «Мониторинг» доступен только администраторам.");
            return "access-denied";
        }

        Map<String, ServiceStatusProbe.ServiceStatus> statuses = new LinkedHashMap<>();
        for (ServiceProbeTarget target : targetsRegistry.targets()) {
            statuses.put(target.displayName(), probe.check(target));
        }
        model.addAttribute("statuses", statuses);
        model.addAttribute("currentPath", "/status");
        model.addAttribute("user", user);
        return "status";
    }

    private boolean isAdmin(SessionUser user) {
        return user != null && ADMIN_ROLE.equalsIgnoreCase(user.role());
    }
}
