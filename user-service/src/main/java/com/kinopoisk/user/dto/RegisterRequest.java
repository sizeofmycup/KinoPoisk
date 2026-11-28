package com.kinopoisk.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Имя пользователя обязательно")
        @Size(min = 3, max = 50, message = "Имя пользователя: от 3 до 50 символов")
        String username,

        @NotBlank(message = "Email обязателен")
        @Email(message = "Некорректный email")
        @Size(max = 120)
        String email,

        @NotBlank(message = "Пароль обязателен")
        @Size(min = 6, max = 72, message = "Пароль: от 6 до 72 символов")
        String password,

        @Size(max = 100)
        String displayName) {
}
