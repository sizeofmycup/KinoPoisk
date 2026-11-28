package com.kinopoisk.library.dto;

import com.kinopoisk.library.domain.MediaType;
import com.kinopoisk.library.domain.WatchStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LibraryEntryRequest(
        @NotNull(message = "Укажите тип контента")
        MediaType contentType,

        @NotNull(message = "Укажите сериал или фильм")
        Long contentId,

        @NotNull(message = "Укажите статус просмотра")
        WatchStatus status,

        @Min(value = 0, message = "Номер сезона не может быть отрицательным")
        Integer currentSeason,

        @Min(value = 0, message = "Номер серии не может быть отрицательным")
        Integer currentEpisode,

        @Size(max = 1000, message = "Заметка не длиннее 1000 символов")
        String note) {
}
