package com.kinopoisk.frontend.dto;

/**
 * Ответ catalog-service на создание тайтла: нужен только id,
 * чтобы перейти на страницу новой записи.
 */
public class ContentCreatedView {

    private Long id;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
}
