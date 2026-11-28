package com.kinopoisk.catalog.web;

import com.kinopoisk.catalog.exception.ForbiddenException;
import org.springframework.stereotype.Component;

/**
 * Проверяет роль пользователя, прокинутую api-gateway в заголовке X-User-Role.
 */
@Component
public class AdminGuard {

    public static final String ADMIN_ROLE = "ADMIN";

    public void requireAdmin(String role) {
        if (role == null || !ADMIN_ROLE.equalsIgnoreCase(role.trim())) {
            throw new ForbiddenException("Действие доступно только администратору");
        }
    }
}
