package com.kinopoisk.user.dto;

import com.kinopoisk.user.domain.Role;
import com.kinopoisk.user.domain.User;

import java.time.Instant;

public record UserDto(
        Long id,
        String username,
        String email,
        String displayName,
        String bio,
        Role role,
        Instant createdAt) {

    public static UserDto from(User user) {
        return new UserDto(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getDisplayName(),
                user.getBio(),
                user.getRole(),
                user.getCreatedAt());
    }
}
