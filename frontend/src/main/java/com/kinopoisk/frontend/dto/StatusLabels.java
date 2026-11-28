package com.kinopoisk.frontend.dto;

import java.util.LinkedHashMap;
import java.util.Map;

public final class StatusLabels {

    private static final Map<String, String> LABELS = new LinkedHashMap<>();

    static {
        LABELS.put("WATCHING", "Смотрю");
        LABELS.put("COMPLETED", "Завершил");
        LABELS.put("DROPPED", "Бросил");
        LABELS.put("PLANNED", "В планах");
    }

    private StatusLabels() {
    }

    public static String label(String status) {
        if (status == null) {
            return "—";
        }
        return LABELS.getOrDefault(status, status);
    }

    public static Map<String, String> all() {
        return LABELS;
    }
}
