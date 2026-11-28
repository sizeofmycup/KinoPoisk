package com.kinopoisk.catalog.service;

import com.kinopoisk.catalog.repository.MovieRepository;
import com.kinopoisk.catalog.repository.SeriesRepository;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Проверяет административное создание сериалов и фильмов, скачивание обложки
 * по ссылке и загрузку файла обложки.
 */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class ContentAdminIntegrationTest {

    private static final String ADMIN = "ADMIN";
    private static final String USER = "USER";
    private static final String ROLE_HEADER = "X-User-Role";

    /** Настоящий PNG 1x1, чтобы проверка по «магическим» байтам проходила как в бою. */
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8DwHwAFAAH/q842iQAAAABJRU5ErkJggg==");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SeriesRepository seriesRepository;

    @Autowired
    private MovieRepository movieRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private HttpServer imageServer;

    @BeforeEach
    void setUp() throws IOException {
        movieRepository.deleteAll();
        seriesRepository.deleteAll();
        cleanPosterDirectory();

        imageServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        imageServer.createContext("/poster.png", exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "image/png");
            exchange.sendResponseHeaders(200, PNG.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(PNG);
            }
        });
        imageServer.start();
    }

    @AfterEach
    void tearDown() {
        if (imageServer != null) {
            imageServer.stop(0);
        }
        cleanPosterDirectory();
    }

    @Test
    @DisplayName("Создание сериала без заголовка роли запрещено")
    void createWithoutRoleIsForbidden() throws Exception {
        mockMvc.perform(post("/api/series")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seriesJson("Без роли", 2024, 1, 8)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Создание сериала обычным пользователем запрещено")
    void createWithUserRoleIsForbidden() throws Exception {
        mockMvc.perform(post("/api/series")
                        .header(ROLE_HEADER, USER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seriesJson("Пользователь", 2024, 1, 8)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Администратор создаёт сериал, он появляется в каталоге")
    void adminCreatesSeries() throws Exception {
        mockMvc.perform(post("/api/series")
                        .header(ROLE_HEADER, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seriesJson("Админский сериал", 2024, 2, 16)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Админский сериал"))
                .andExpect(jsonPath("$.status").value("Идёт"))
                .andExpect(jsonPath("$.seasonsCount").value(2))
                .andExpect(jsonPath("$.genres[0]").value("Драма"));

        assertThat(seriesRepository.count()).isEqualTo(1);

        Long id = seriesRepository.findAll().get(0).getId();
        mockMvc.perform(get("/api/series/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Админский сериал"));

        mockMvc.perform(get("/api/catalog").param("q", "Админский"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Админский сериал"))
                .andExpect(jsonPath("$.content[0].mediaType").value("SERIES"));
    }

    @Test
    @DisplayName("Неверные данные возвращают 400 и карту ошибок по полям")
    void invalidPayloadReturnsFieldErrors() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "  ");
        body.put("releaseYear", 2024);
        body.put("status", "Идёт");
        body.put("seasonsCount", 0);
        body.put("episodesCount", 8);
        body.put("genres", List.of("Драма"));

        mockMvc.perform(post("/api/series")
                        .header(ROLE_HEADER, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.title").exists())
                .andExpect(jsonPath("$.fields.seasonsCount").exists());

        assertThat(seriesRepository.count()).isZero();
    }

    @Test
    @DisplayName("Администратор создаёт фильм")
    void adminCreatesMovie() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "Админский фильм");
        body.put("releaseYear", 2023);
        body.put("country", "Россия");
        body.put("status", "Вышел");
        body.put("durationMinutes", 118);
        body.put("genres", List.of("Драма", "Комедия"));

        mockMvc.perform(post("/api/movies")
                        .header(ROLE_HEADER, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Админский фильм"))
                .andExpect(jsonPath("$.durationMinutes").value(118));

        assertThat(movieRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Обложка по ссылке скачивается и потом отдаётся как картинка")
    void posterIsDownloadedFromUrl() throws Exception {
        int port = imageServer.getAddress().getPort();
        String url = "http://127.0.0.1:" + port + "/poster.png";

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "С обложкой по ссылке");
        body.put("releaseYear", 2024);
        body.put("status", "Идёт");
        body.put("seasonsCount", 1);
        body.put("episodesCount", 8);
        body.put("genres", List.of("Драма"));
        body.put("posterUrl", url);

        MvcResult result = mockMvc.perform(post("/api/series")
                        .header(ROLE_HEADER, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.posterVersion").isNotEmpty())
                .andReturn();

        long id = jsonMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("id").asLong();

        mockMvc.perform(get("/api/posters/series/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG));
    }

    @Test
    @DisplayName("Ссылка, которая не отдаёт картинку, отклоняется")
    void posterUrlWithoutImageIsRejected() throws Exception {
        HttpServer textServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        textServer.createContext("/text", exchange -> {
            byte[] payload = "not an image".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/plain");
            exchange.sendResponseHeaders(200, payload.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(payload);
            }
        });
        textServer.start();
        try {
            int port = textServer.getAddress().getPort();
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("title", "Плохая ссылка");
            body.put("releaseYear", 2024);
            body.put("status", "Идёт");
            body.put("seasonsCount", 1);
            body.put("episodesCount", 8);
            body.put("genres", List.of("Драма"));
            body.put("posterUrl", "http://127.0.0.1:" + port + "/text");

            mockMvc.perform(post("/api/series")
                            .header(ROLE_HEADER, ADMIN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(body)))
                    .andExpect(status().isBadRequest());

            assertThat(seriesRepository.count()).isZero();
        } finally {
            textServer.stop(0);
        }
    }

    @Test
    @DisplayName("Администратор загружает файл обложки, обложка отдаётся с типом PNG")
    void adminUploadsPosterFile() throws Exception {
        long id = createSeries("С загрузкой файла");
        MockMultipartFile file = new MockMultipartFile("file", "cover.png", "image/png", PNG);

        mockMvc.perform(multipart("/api/posters/series/{id}", id)
                        .file(file)
                        .header(ROLE_HEADER, ADMIN))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/posters/series/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG));

        mockMvc.perform(get("/api/series/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.posterVersion").isNotEmpty());
    }

    @Test
    @DisplayName("Загрузка обложки обычным пользователем запрещена")
    void userCannotUploadPoster() throws Exception {
        long id = createSeries("Чужая обложка");
        MockMultipartFile file = new MockMultipartFile("file", "cover.png", "image/png", PNG);

        mockMvc.perform(multipart("/api/posters/series/{id}", id)
                        .file(file)
                        .header(ROLE_HEADER, USER))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Файл, который не является картинкой, отклоняется")
    void nonImageUploadIsRejected() throws Exception {
        long id = createSeries("Не картинка");
        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain",
                "hello".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/posters/series/{id}", id)
                        .file(file)
                        .header(ROLE_HEADER, ADMIN))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Администратор удаляет сериал вместе с обложкой")
    void adminDeletesSeries() throws Exception {
        long id = createSeries("Временный сериал");
        MockMultipartFile file = new MockMultipartFile("file", "cover.png", "image/png", PNG);
        mockMvc.perform(multipart("/api/posters/series/{id}", id)
                        .file(file)
                        .header(ROLE_HEADER, ADMIN))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/series/{id}", id).header(ROLE_HEADER, ADMIN))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/series/{id}", id))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/posters/series/{id}", id))
                .andExpect(status().isNotFound());
        assertThat(seriesRepository.count()).isZero();
    }

    @Test
    @DisplayName("Удаление сериала обычным пользователем запрещено")
    void userCannotDeleteSeries() throws Exception {
        long id = createSeries("Не удалять");
        mockMvc.perform(delete("/api/series/{id}", id).header(ROLE_HEADER, USER))
                .andExpect(status().isForbidden());
        assertThat(seriesRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Администратор обновляет сериал, изменения видны в каталоге")
    void adminUpdatesSeries() throws Exception {
        long id = createSeries("До правки");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "После правки");
        body.put("originalTitle", "After Edit");
        body.put("description", "Новое описание");
        body.put("releaseYear", 2025);
        body.put("endYear", 2026);
        body.put("country", "Россия");
        body.put("status", "Завершён");
        body.put("seasonsCount", 3);
        body.put("episodesCount", 30);
        body.put("episodeDuration", 50);
        body.put("genres", List.of("Драма", "Триллер"));

        mockMvc.perform(put("/api/series/{id}", id)
                        .header(ROLE_HEADER, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("После правки"))
                .andExpect(jsonPath("$.status").value("Завершён"))
                .andExpect(jsonPath("$.seasonsCount").value(3))
                .andExpect(jsonPath("$.genres.length()").value(2));

        mockMvc.perform(get("/api/catalog").param("q", "После правки"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("После правки"))
                .andExpect(jsonPath("$.content[0].mediaType").value("SERIES"));
    }

    @Test
    @DisplayName("Администратор обновляет фильм")
    void adminUpdatesMovie() throws Exception {
        long id = createMovie("До правки");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "Фильм после правки");
        body.put("releaseYear", 2021);
        body.put("country", "Франция");
        body.put("status", "Вышел");
        body.put("durationMinutes", 99);
        body.put("genres", List.of("Комедия"));

        mockMvc.perform(put("/api/movies/{id}", id)
                        .header(ROLE_HEADER, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Фильм после правки"))
                .andExpect(jsonPath("$.durationMinutes").value(99));

        mockMvc.perform(get("/api/movies/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.country").value("Франция"));
    }

    @Test
    @DisplayName("Обычный пользователь не может обновлять сериал")
    void userCannotUpdateSeries() throws Exception {
        long id = createSeries("Не менять");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "Взлом");
        body.put("releaseYear", 2024);
        body.put("status", "Идёт");
        body.put("seasonsCount", 1);
        body.put("episodesCount", 8);
        body.put("genres", List.of("Драма"));

        mockMvc.perform(put("/api/series/{id}", id)
                        .header(ROLE_HEADER, USER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/series/{id}", id))
                .andExpect(jsonPath("$.title").value("Не менять"));
    }

    @Test
    @DisplayName("Неверные данные при обновлении возвращают карту ошибок по полям")
    void updateValidationReturnsFieldErrors() throws Exception {
        long id = createSeries("Валидация");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "  ");
        body.put("releaseYear", 2024);
        body.put("status", "Идёт");
        body.put("seasonsCount", 0);
        body.put("episodesCount", 8);
        body.put("genres", List.of("Драма"));

        mockMvc.perform(put("/api/series/{id}", id)
                        .header(ROLE_HEADER, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.title").exists())
                .andExpect(jsonPath("$.fields.seasonsCount").exists());
    }

    @Test
    @DisplayName("Обновление несуществующего сериала возвращает 404")
    void updateMissingSeriesReturnsNotFound() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "Нет такого");
        body.put("releaseYear", 2024);
        body.put("status", "Идёт");
        body.put("seasonsCount", 1);
        body.put("episodesCount", 8);
        body.put("genres", List.of("Драма"));

        mockMvc.perform(put("/api/series/{id}", 99999L)
                        .header(ROLE_HEADER, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Администратор удаляет обложку, возвращается сгенерированная заглушка")
    void adminDeletesPoster() throws Exception {
        long id = createSeries("С обложкой");
        MockMultipartFile file = new MockMultipartFile("file", "cover.png", "image/png", PNG);
        mockMvc.perform(multipart("/api/posters/series/{id}", id)
                        .file(file)
                        .header(ROLE_HEADER, ADMIN))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/posters/series/{id}", id).header(ROLE_HEADER, ADMIN))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/posters/series/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<svg")));
    }

    @Test
    @DisplayName("Обычный пользователь не может удалить обложку")
    void userCannotDeletePoster() throws Exception {
        long id = createSeries("Обложка под защитой");

        mockMvc.perform(delete("/api/posters/series/{id}", id).header(ROLE_HEADER, USER))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Обложку можно загрузить ссылкой через multipart-поле url")
    void adminUploadsPosterByUrlField() throws Exception {
        int port = imageServer.getAddress().getPort();
        String url = "http://127.0.0.1:" + port + "/poster.png";
        long id = createSeries("Обложка ссылкой");

        mockMvc.perform(multipart("/api/posters/series/{id}", id)
                        .param("url", url)
                        .header(ROLE_HEADER, ADMIN))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/posters/series/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG));
    }

    private long createSeries(String title) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/series")
                        .header(ROLE_HEADER, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seriesJson(title, 2024, 1, 8)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = jsonMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return node.get("id").asLong();
    }

    private long createMovie(String title) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("releaseYear", 2020);
        body.put("status", "Вышел");
        body.put("durationMinutes", 118);
        body.put("genres", List.of("Драма"));

        MvcResult result = mockMvc.perform(post("/api/movies")
                        .header(ROLE_HEADER, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = jsonMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return node.get("id").asLong();
    }

    private String seriesJson(String title, int releaseYear, int seasons, int episodes) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("originalTitle", title + " (original)");
        body.put("description", "Описание " + title);
        body.put("releaseYear", releaseYear);
        body.put("country", "США");
        body.put("status", "Идёт");
        body.put("seasonsCount", seasons);
        body.put("episodesCount", episodes);
        body.put("episodeDuration", 45);
        body.put("genres", List.of("Драма"));
        return json(body);
    }

    private String json(Object value) {
        try {
            return jsonMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void cleanPosterDirectory() {
        Path dir = Path.of("target", "test-posters");
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(Files::isRegularFile).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // не мешает тестам
                }
            });
        } catch (IOException ignored) {
            // не мешает тестам
        }
    }
}
