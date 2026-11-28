package com.kinopoisk.frontend.dto;

import java.util.List;

public class FilterOptionsView {

    private List<String> genres = List.of();
    private List<String> countries = List.of();
    private List<String> statuses = List.of();
    private List<Integer> years = List.of();

    public List<String> getGenres() {
        return genres;
    }

    public void setGenres(List<String> genres) {
        this.genres = genres == null ? List.of() : genres;
    }

    public List<String> getCountries() {
        return countries;
    }

    public void setCountries(List<String> countries) {
        this.countries = countries == null ? List.of() : countries;
    }

    public List<String> getStatuses() {
        return statuses;
    }

    public void setStatuses(List<String> statuses) {
        this.statuses = statuses == null ? List.of() : statuses;
    }

    public List<Integer> getYears() {
        return years;
    }

    public void setYears(List<Integer> years) {
        this.years = years == null ? List.of() : years;
    }
}
