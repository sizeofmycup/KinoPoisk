package com.kinopoisk.catalog.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Запрос администратора на создание фильма.
 */
public record MovieCreateRequest(
        @NotBlank(message = "Укажите название")
        @Size(max = 200, message = "Название не должно превышать 200 символов")
        String title,

        @Size(max = 200, message = "Оригинальное название не должно превышать 200 символов")
        String originalTitle,

        @Size(max = 2000, message = "Описание не должно превышать 2000 символов")
        String description,

        @NotNull(message = "Укажите год выпуска")
        @Min(value = 1888, message = "Год выпуска должен быть не раньше 1888")
        @Max(value = 2100, message = "Год выпуска должен быть не позже 2100")
        Integer releaseYear,

        @Size(max = 60, message = "Страна не должна превышать 60 символов")
        String country,

        @NotBlank(message = "Выберите статус")
        @Size(max = 40, message = "Статус не должен превышать 40 символов")
        String status,

        @NotNull(message = "Укажите длительность фильма")
        @Min(value = 1, message = "Длительность должна быть не меньше 1 минуты")
        @Max(value = 600, message = "Длительность должна быть не больше 600 минут")
        Integer durationMinutes,

        @NotEmpty(message = "Укажите хотя бы один жанр")
        @Size(max = 20, message = "Слишком много жанров")
        List<@NotBlank(message = "Жанр не может быть пустым")
                @Size(max = 40, message = "Жанр не должен превышать 40 символов") String> genres,

        @Size(max = 1000, message = "Ссылка на обложку слишком длинная")
        String posterUrl) {
}
