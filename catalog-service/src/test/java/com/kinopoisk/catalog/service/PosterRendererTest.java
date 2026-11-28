package com.kinopoisk.catalog.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class PosterRendererTest {

    private final PosterRenderer renderer = new PosterRenderer();

    @Test
    @DisplayName("Обложка содержит фон и крупную первую букву названия")
    void rendersBackgroundAndInitialLetter() {
        String svg = render("Во все тяжкие", "series");

        assertThat(svg).contains("<svg", "<linearGradient", "<rect", "<text");
        assertThat(svg).contains(">В</text>");
        assertThat(svg).doesNotContain("Во все", "тяжкие");
    }

    @Test
    @DisplayName("Буква берётся из начала названия и переводится в верхний регистр")
    void letterIsUppercased() {
        assertThat(render("матрица", "movie")).contains(">М</text>");
    }

    @Test
    @DisplayName("Для пустого названия рисуется знак вопроса")
    void blankTitleUsesQuestionMark() {
        assertThat(render("   ", "series")).contains(">?</text>");
        assertThat(render(null, "movie")).contains(">?</text>");
    }

    @Test
    @DisplayName("Спецсимволы в первой букве экранируются")
    void escapesSpecialCharacters() {
        assertThat(render("&co", "movie")).contains(">&amp;</text>");
    }

    private String render(String title, String kind) {
        return new String(renderer.render(title, kind), StandardCharsets.UTF_8);
    }
}
