package com.kinopoisk.frontend.session;

import com.kinopoisk.frontend.dto.UserView;

public record SessionUser(
        Long id,
        String username,
        String displayName,
        String email,
        String bio,
        String role,
        String token) {

    public static SessionUser from(UserView user, String token) {
        return new SessionUser(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getEmail(),
                user.getBio(),
                user.getRole(),
                token);
    }

    public String label() {
        return displayName == null || displayName.isBlank() ? username : displayName;
    }
}
