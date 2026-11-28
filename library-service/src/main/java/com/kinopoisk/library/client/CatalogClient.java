package com.kinopoisk.library.client;

import com.kinopoisk.library.dto.ContentSummaryDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "catalog-service", path = "/api",
        fallbackFactory = CatalogClientFallbackFactory.class)
public interface CatalogClient {

    @GetMapping("/series/{id}")
    ContentSummaryDto getSeries(@PathVariable("id") Long id);

    @GetMapping("/series/batch")
    List<ContentSummaryDto> getSeriesByIds(@RequestParam("ids") List<Long> ids);

    @GetMapping("/movies/{id}")
    ContentSummaryDto getMovie(@PathVariable("id") Long id);

    @GetMapping("/movies/batch")
    List<ContentSummaryDto> getMoviesByIds(@RequestParam("ids") List<Long> ids);
}
