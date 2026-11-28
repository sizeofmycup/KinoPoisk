package com.kinopoisk.user.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "Укажите имя пользователя или email") String username,
        @NotBlank(message = "Укажите пароль") String password) {
}
