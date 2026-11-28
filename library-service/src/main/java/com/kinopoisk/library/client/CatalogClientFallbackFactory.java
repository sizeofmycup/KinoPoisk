package com.kinopoisk.library.client;

import com.kinopoisk.library.dto.ContentSummaryDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CatalogClientFallbackFactory implements FallbackFactory<CatalogClient> {

    private static final Logger log = LoggerFactory.getLogger(CatalogClientFallbackFactory.class);

    @Override
    public CatalogClient create(Throwable cause) {
        log.warn("catalog-service недоступен, используется резервный ответ: {}", cause.getMessage());
        return new CatalogClient() {
            @Override
            public ContentSummaryDto getSeries(Long id) {
                return ContentSummaryDto.unavailable(id);
            }

            @Override
            public List<ContentSummaryDto> getSeriesByIds(List<Long> ids) {
                return ids.stream().map(ContentSummaryDto::unavailable).toList();
            }

            @Override
            public ContentSummaryDto getMovie(Long id) {
                return ContentSummaryDto.unavailable(id);
            }

            @Override
            public List<ContentSummaryDto> getMoviesByIds(List<Long> ids) {
                return ids.stream().map(ContentSummaryDto::unavailable).toList();
            }
        };
    }
}
