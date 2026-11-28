package com.kinopoisk.user.exception;

/**
 * Ошибка валидации конкретного поля формы.
 * Фронтенд показывает текст ошибки красным под соответствующим полем.
 */
public class FieldValidationException extends RuntimeException {

    private final String field;

    public FieldValidationException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
