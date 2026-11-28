package com.kinopoisk.catalog.service;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Простая обложка-заглушка: градиентный фон и крупная первая буква названия по центру.
 */
@Component
public class PosterRenderer {

    private static final int WIDTH = 300;
    private static final int HEIGHT = 450;

    public byte[] render(String seed, String kind) {
        String safeSeed = seed == null || seed.isBlank() ? "?" : seed.trim();
        int hash = safeSeed.hashCode();
        boolean movie = "movie".equalsIgnoreCase(kind);

        int hue = movie ? (Math.floorMod(hash, 360) + 190) % 360 : Math.floorMod(hash, 360);
        int hue2 = (hue + 40) % 360;
        String letter = escape(firstLetter(safeSeed));

        String svg = """
                <?xml version="1.0" encoding="UTF-8"?>
                <svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d" viewBox="0 0 %d %d">
                  <defs>
                    <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1">
                      <stop offset="0%%" stop-color="hsl(%d,55%%,34%%)"/>
                      <stop offset="100%%" stop-color="hsl(%d,60%%,12%%)"/>
                    </linearGradient>
                  </defs>
                  <rect width="%d" height="%d" fill="url(#bg)"/>
                  <text x="%d" y="%d" fill="#ffffff" fill-opacity="0.9"
                        font-family="Segoe UI, Arial, sans-serif" font-size="190" font-weight="700"
                        text-anchor="middle" dominant-baseline="central">%s</text>
                </svg>
                """.formatted(WIDTH, HEIGHT, WIDTH, HEIGHT, hue, hue2, WIDTH, HEIGHT,
                WIDTH / 2, HEIGHT / 2, letter);

        return svg.getBytes(StandardCharsets.UTF_8);
    }

    private String firstLetter(String value) {
        return new String(Character.toChars(value.codePointAt(0))).toUpperCase(Locale.ROOT);
    }

    private String escape(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
