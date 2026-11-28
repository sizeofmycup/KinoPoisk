package com.kinopoisk.frontend.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Запрещает браузеру кэшировать HTML-страницы, чтобы изменения интерфейса
 * были видны сразу после перезагрузки. Статика и обложки кэшируются как обычно
 * (у обложек версия зашита в URL).
 */
@Component
public class HtmlCacheControlFilter extends OncePerRequestFilter {

    private static final List<String> CACHEABLE_PREFIXES = List.of(
            "/css/", "/js/", "/img/", "/poster/", "/webjars/", "/actuator/", "/favicon");

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean cacheable = CACHEABLE_PREFIXES.stream().anyMatch(path::startsWith);
        if (!cacheable) {
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store, must-revalidate");
            response.setHeader(HttpHeaders.PRAGMA, "no-cache");
            response.setDateHeader(HttpHeaders.EXPIRES, 0);
        }
        filterChain.doFilter(request, response);
    }
}
