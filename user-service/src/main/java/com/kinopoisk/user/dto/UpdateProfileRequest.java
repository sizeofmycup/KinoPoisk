package com.kinopoisk.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(max = 100) String displayName,
        @Size(max = 500) String bio,
        @Email(message = "Некорректный email") @Size(max = 120) String email) {
}
