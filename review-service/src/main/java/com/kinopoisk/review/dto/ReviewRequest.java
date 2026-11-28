package com.kinopoisk.review.dto;

import com.kinopoisk.review.domain.MediaType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewRequest(
        @NotNull(message = "Укажите тип контента")
        MediaType mediaType,

        @NotNull(message = "Укажите сериал или фильм")
        Long contentId,

        @NotNull(message = "Поставьте оценку")
        @Min(value = 1, message = "Оценка от 1 до 10")
        @Max(value = 10, message = "Оценка от 1 до 10")
        Integer rating,

        @Size(max = 2000, message = "Отзыв не длиннее 2000 символов")
        String text) {
}
