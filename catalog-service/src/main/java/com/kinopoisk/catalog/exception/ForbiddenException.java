package com.kinopoisk.catalog.exception;

/**
 * Действие разрешено только администратору.
 */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
