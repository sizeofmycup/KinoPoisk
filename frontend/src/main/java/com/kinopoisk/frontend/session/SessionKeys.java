package com.kinopoisk.frontend.session;

import jakarta.servlet.http.HttpSession;

public final class SessionKeys {

    public static final String USER = "sessionUser";

    private SessionKeys() {
    }

    public static SessionUser current(HttpSession session) {
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(USER);
        return value instanceof SessionUser user ? user : null;
    }
}
