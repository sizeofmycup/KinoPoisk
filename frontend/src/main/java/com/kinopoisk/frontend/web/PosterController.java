package com.kinopoisk.frontend.web;

import com.kinopoisk.frontend.client.GatewayClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Проксирует обложки с catalog-service и отдаёт общую заглушку,
 * если обложка недоступна или у элемента её нет.
 */
@Controller
public class PosterController {

    private static final Logger log = LoggerFactory.getLogger(PosterController.class);

    private static final String PLACEHOLDER_RESOURCE = "static/img/posters/placeholder.svg";

    private static final MediaType IMAGE_SVG = MediaType.valueOf("image/svg+xml");

    private final GatewayClient gateway;

    public PosterController(GatewayClient gateway) {
        this.gateway = gateway;
    }

    @GetMapping("/poster/{kind}/{id}")
    public ResponseEntity<byte[]> poster(@PathVariable String kind, @PathVariable Long id) {
        GatewayClient.PosterImage poster = gateway.getPoster(kind, id);
        if (poster != null && poster.data().length > 0) {
            return ResponseEntity.ok()
                    .contentType(poster.contentType())
                    .cacheControl(CacheControl.maxAge(Duration.ofHours(6)).cachePublic())
                    .header("X-Content-Type-Options", "nosniff")
                    .body(poster.data());
        }
        return ResponseEntity.ok()
                .contentType(IMAGE_SVG)
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)))
                .body(placeholder());
    }

    private byte[] placeholder() {
        try (InputStream in = new ClassPathResource(PLACEHOLDER_RESOURCE).getInputStream()) {
            return in.readAllBytes();
        } catch (IOException ex) {
            log.warn("Не удалось прочитать заглушку обложки: {}", ex.getMessage());
            return ("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"300\" height=\"450\">"
                    + "<rect width=\"300\" height=\"450\" fill=\"#2b2f36\"/>"
                    + "<text x=\"150\" y=\"225\" fill=\"#ffffff\" fill-opacity=\"0.9\" "
                    + "font-family=\"Segoe UI, Arial, sans-serif\" font-size=\"190\" font-weight=\"700\" "
                    + "text-anchor=\"middle\" dominant-baseline=\"central\">?</text></svg>")
                    .getBytes(StandardCharsets.UTF_8);
        }
    }
}
