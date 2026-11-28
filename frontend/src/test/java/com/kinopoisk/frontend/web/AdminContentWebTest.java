package com.kinopoisk.frontend.web;

import com.kinopoisk.frontend.client.GatewayClient;
import com.kinopoisk.frontend.dto.AuthResponseView;
import com.kinopoisk.frontend.dto.ContentCardView;
import com.kinopoisk.frontend.dto.ContentCreatedView;
import com.kinopoisk.frontend.dto.UserView;
import com.kinopoisk.frontend.session.SessionKeys;
import com.kinopoisk.frontend.session.SessionUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Административная форма создания контента во фронтенде.
 */
@SpringBootTest
@ActiveProfiles("test")
class AdminContentWebTest {

    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8DwHwAFAAH/q842iQAAAABJRU5ErkJggg==");

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @MockitoBean
    private GatewayClient gateway;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    private SessionUser sessionUser(long id, String username, String role) {
        UserView user = new UserView();
        user.setId(id);
        user.setUsername(username);
        user.setRole(role);
        AuthResponseView auth = new AuthResponseView();
        auth.setAccessToken("test-token");
        auth.setUser(user);
        return SessionUser.from(user, "test-token");
    }

    private ContentCreatedView created(long id) {
        ContentCreatedView view = new ContentCreatedView();
        view.setId(id);
        return view;
    }

    @Test
    @DisplayName("Администратор видит форму создания и пункт «Добавить» в меню")
    void adminSeesCreationForm() throws Exception {
        mockMvc.perform(get("/admin/content/new").sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-content-form"))
                .andExpect(model().attribute("type", "SERIES"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Новый сериал")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Без обложки")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Загрузить файл")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Указать ссылку на картинку")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Добавить")));
    }

    @Test
    @DisplayName("Страница фильма во вкладке админа открывается с полем длительности")
    void adminSeesMovieForm() throws Exception {
        mockMvc.perform(get("/admin/content/new")
                        .param("type", "MOVIE")
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("type", "MOVIE"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Новый фильм")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Длительность, мин")));
    }

    @Test
    @DisplayName("Обычному пользователю форма создания недоступна")
    void regularUserIsDenied() throws Exception {
        mockMvc.perform(get("/admin/content/new").sessionAttr(SessionKeys.USER, sessionUser(5L, "viewer", "USER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/access-denied?message=*"));
    }

    @Test
    @DisplayName("Анонимного пользователя форма отправляет на вход")
    void anonymousIsRedirected() throws Exception {
        mockMvc.perform(get("/admin/content/new"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    @DisplayName("Ошибки формы показываются красным текстом без обращения к сервису")
    void validationErrorsRenderWithoutGatewayCall() throws Exception {
        mockMvc.perform(post("/admin/content/new")
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN"))
                        .param("type", "SERIES")
                        .param("title", " ")
                        .param("releaseYear", "2024")
                        .param("seasonsCount", "0")
                        .param("episodesCount", "8")
                        .param("genres", "Драма")
                        .param("posterMode", "none"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-content-form"))
                .andExpect(model().attributeExists("fieldErrors"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Укажите название")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("field-error")));

        verify(gateway, never()).createSeries(anyString(), anyMap());
    }

    @Test
    @DisplayName("Успешное создание сериала перенаправляет на его страницу")
    void createsSeriesAndRedirects() throws Exception {
        when(gateway.createSeries(eq("test-token"), anyMap())).thenReturn(created(77L));

        mockMvc.perform(post("/admin/content/new")
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN"))
                        .param("type", "SERIES")
                        .param("title", "Новый сериал")
                        .param("releaseYear", "2024")
                        .param("status", "Идёт")
                        .param("seasonsCount", "2")
                        .param("episodesCount", "16")
                        .param("genres", "Драма, Криминал")
                        .param("posterMode", "none"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/series/77"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.forClass(Map.class);
        verify(gateway).createSeries(eq("test-token"), body.capture());
        assertThat(body.getValue()).containsEntry("title", "Новый сериал");
        assertThat(body.getValue()).containsEntry("status", "Идёт");
        assertThat(body.getValue()).containsEntry("seasonsCount", 2);
        assertThat(body.getValue()).containsEntry("genres", java.util.List.of("Драма", "Криминал"));
        verify(gateway, never()).uploadPoster(anyString(), anyString(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Создание фильма передаёт длительность и статус «Вышел»")
    void createsMovie() throws Exception {
        when(gateway.createMovie(eq("test-token"), anyMap())).thenReturn(created(12L));

        mockMvc.perform(post("/admin/content/new")
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN"))
                        .param("type", "MOVIE")
                        .param("title", "Новый фильм")
                        .param("releaseYear", "2023")
                        .param("durationMinutes", "135")
                        .param("genres", "Драма")
                        .param("posterMode", "none"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/movies/12"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.forClass(Map.class);
        verify(gateway).createMovie(eq("test-token"), body.capture());
        assertThat(body.getValue()).containsEntry("durationMinutes", 135);
        assertThat(body.getValue()).containsEntry("status", "Вышел");
    }

    @Test
    @DisplayName("Ссылка на обложку передаётся в сервис каталога без загрузки файла")
    void passesPosterUrl() throws Exception {
        when(gateway.createSeries(eq("test-token"), anyMap())).thenReturn(created(9L));

        mockMvc.perform(post("/admin/content/new")
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN"))
                        .param("type", "SERIES")
                        .param("title", "С обложкой")
                        .param("releaseYear", "2024")
                        .param("status", "Идёт")
                        .param("seasonsCount", "1")
                        .param("episodesCount", "8")
                        .param("genres", "Драма")
                        .param("posterMode", "url")
                        .param("posterUrl", "https://example.com/cover.png"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/series/9"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.forClass(Map.class);
        verify(gateway).createSeries(eq("test-token"), body.capture());
        assertThat(body.getValue()).containsEntry("posterUrl", "https://example.com/cover.png");
        verify(gateway, never()).uploadPoster(anyString(), anyString(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Загруженный файл обложки отправляется отдельным запросом")
    void uploadsPosterFile() throws Exception {
        when(gateway.createSeries(eq("test-token"), anyMap())).thenReturn(created(5L));
        MockMultipartFile file = new MockMultipartFile("posterFile", "cover.png", "image/png", PNG);

        mockMvc.perform(multipart("/admin/content/new")
                        .file(file)
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN"))
                        .param("type", "SERIES")
                        .param("title", "С файлом")
                        .param("releaseYear", "2024")
                        .param("status", "Идёт")
                        .param("seasonsCount", "1")
                        .param("episodesCount", "8")
                        .param("genres", "Драма")
                        .param("posterMode", "file"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/series/5"));

        verify(gateway).uploadPoster(eq("test-token"), eq("series"), eq(5L),
                eq(PNG), eq("cover.png"), eq("image/png"));
    }

    @Test
    @DisplayName("Ссылка без http:// отклоняется с ошибкой под полем")
    void rejectsRelativePosterUrl() throws Exception {
        mockMvc.perform(post("/admin/content/new")
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN"))
                        .param("type", "SERIES")
                        .param("title", "Плохая ссылка")
                        .param("releaseYear", "2024")
                        .param("status", "Идёт")
                        .param("seasonsCount", "1")
                        .param("episodesCount", "8")
                        .param("genres", "Драма")
                        .param("posterMode", "url")
                        .param("posterUrl", "example.com/cover.png"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-content-form"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("http://")));

        verify(gateway, never()).createSeries(anyString(), anyMap());
    }

    @Test
    @DisplayName("Ошибка сервиса каталога выводится на форме")
    void gatewayErrorIsShown() throws Exception {
        when(gateway.createSeries(eq("test-token"), anyMap())).thenThrow(new org.springframework.web.client.HttpServerErrorException(
                org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR));

        mockMvc.perform(post("/admin/content/new")
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN"))
                        .param("type", "SERIES")
                        .param("title", "Сломанный сервис")
                        .param("releaseYear", "2024")
                        .param("status", "Идёт")
                        .param("seasonsCount", "1")
                        .param("episodesCount", "8")
                        .param("genres", "Драма")
                        .param("posterMode", "none"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-content-form"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Не удалось сохранить")));
    }

    /* ------------------------------------------------------------ редактирование и удаление */

    @Test
    @DisplayName("Форма редактирования сериала заполнена текущими данными и текущей обложкой")
    void editFormIsPrefilled() throws Exception {
        ContentCardView content = contentView(59L, ContentCardView.SERIES, "Сериал для правки");
        content.setPosterVersion("stored-59.png");
        when(gateway.getSeries(59L)).thenReturn(Optional.of(content));

        mockMvc.perform(get("/admin/content/series/59/edit")
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-content-form"))
                .andExpect(model().attribute("editing", true))
                .andExpect(model().attribute("contentId", 59L))
                .andExpect(model().attribute("kind", "series"))
                .andExpect(model().attribute("hasPoster", true))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Редактировать сериал")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Оставить текущую обложку")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/admin/content/series/59/edit")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Сериал для правки")));
    }

    @Test
    @DisplayName("Сохранение изменений отправляет PUT и оставляет обложку без изменений")
    void updatesSeriesWithoutTouchingPoster() throws Exception {
        when(gateway.getSeries(59L)).thenReturn(Optional.of(
                contentView(59L, ContentCardView.SERIES, "Старое название")));

        mockMvc.perform(post("/admin/content/series/59/edit")
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN"))
                        .param("title", "Новое название")
                        .param("releaseYear", "2025")
                        .param("status", "Завершён")
                        .param("seasonsCount", "4")
                        .param("episodesCount", "40")
                        .param("genres", "Драма, Триллер")
                        .param("posterMode", "keep"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/series/59"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.forClass(Map.class);
        verify(gateway).updateSeries(eq("test-token"), eq(59L), body.capture());
        assertThat(body.getValue()).containsEntry("title", "Новое название");
        assertThat(body.getValue()).containsEntry("status", "Завершён");
        assertThat(body.getValue()).containsEntry("seasonsCount", 4);
        assertThat(body.getValue()).doesNotContainKey("posterUrl");
        verify(gateway, never()).uploadPoster(anyString(), anyString(), any(), any(), any(), any());
        verify(gateway, never()).uploadPosterFromUrl(anyString(), anyString(), any(), anyString());
        verify(gateway, never()).deletePoster(anyString(), anyString(), any());
    }

    @Test
    @DisplayName("Изменение обложки фильма по ссылке вызывает отдельный запрос")
    void updatesMoviePosterFromUrl() throws Exception {
        when(gateway.getMovie(35L)).thenReturn(Optional.of(
                contentView(35L, ContentCardView.MOVIE, "Фильм")));

        mockMvc.perform(post("/admin/content/movie/35/edit")
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN"))
                        .param("title", "Фильм обновлённый")
                        .param("releaseYear", "2022")
                        .param("durationMinutes", "128")
                        .param("genres", "Комедия")
                        .param("posterMode", "url")
                        .param("posterUrl", "https://example.com/movie.png"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/movies/35"));

        verify(gateway).updateMovie(eq("test-token"), eq(35L), anyMap());
        verify(gateway).uploadPosterFromUrl("test-token", "movie", 35L, "https://example.com/movie.png");
    }

    @Test
    @DisplayName("Новый файл обложки при редактировании загружается после сохранения")
    void updatesPosterWithFile() throws Exception {
        when(gateway.getSeries(59L)).thenReturn(Optional.of(
                contentView(59L, ContentCardView.SERIES, "Сериал")));
        MockMultipartFile file = new MockMultipartFile("posterFile", "cover.png", "image/png", PNG);

        mockMvc.perform(multipart("/admin/content/series/59/edit")
                        .file(file)
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN"))
                        .param("title", "Сериал")
                        .param("releaseYear", "2024")
                        .param("status", "Идёт")
                        .param("seasonsCount", "2")
                        .param("episodesCount", "16")
                        .param("genres", "Драма")
                        .param("posterMode", "file"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/series/59"));

        verify(gateway).uploadPoster(eq("test-token"), eq("series"), eq(59L),
                eq(PNG), eq("cover.png"), eq("image/png"));
        verify(gateway, never()).uploadPosterFromUrl(anyString(), anyString(), any(), anyString());
    }

    @Test
    @DisplayName("Режим «без обложки» при редактировании удаляет текущую обложку")
    void removesPosterOnEdit() throws Exception {
        when(gateway.getSeries(59L)).thenReturn(Optional.of(
                contentView(59L, ContentCardView.SERIES, "Сериал")));

        mockMvc.perform(post("/admin/content/series/59/edit")
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN"))
                        .param("title", "Сериал")
                        .param("releaseYear", "2024")
                        .param("status", "Идёт")
                        .param("seasonsCount", "2")
                        .param("episodesCount", "16")
                        .param("genres", "Драма")
                        .param("posterMode", "none"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/series/59"));

        verify(gateway).deletePoster("test-token", "series", 59L);
        verify(gateway, never()).uploadPoster(anyString(), anyString(), any(), any(), any(), any());
        verify(gateway, never()).uploadPosterFromUrl(anyString(), anyString(), any(), anyString());
    }

    @Test
    @DisplayName("Ошибка валидации при редактировании не вызывает сервис каталога")
    void editValidationKeepsForm() throws Exception {
        when(gateway.getSeries(59L)).thenReturn(Optional.of(
                contentView(59L, ContentCardView.SERIES, "Сериал")));

        mockMvc.perform(post("/admin/content/series/59/edit")
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN"))
                        .param("title", " ")
                        .param("releaseYear", "2024")
                        .param("status", "Идёт")
                        .param("seasonsCount", "0")
                        .param("episodesCount", "16")
                        .param("genres", "Драма")
                        .param("posterMode", "keep"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin-content-form"))
                .andExpect(model().attribute("editing", true))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Укажите название")));

        verify(gateway, never()).updateSeries(anyString(), any(), anyMap());
    }

    @Test
    @DisplayName("Администратор удаляет фильм и возвращается в каталог")
    void deletesMovieAndRedirectsToCatalog() throws Exception {
        mockMvc.perform(post("/admin/content/movie/12/delete")
                        .sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"));

        verify(gateway).deleteContent("test-token", "movie", 12L);
    }

    @Test
    @DisplayName("Обычный пользователь не может редактировать и удалять тайтлы")
    void regularUserCannotEditOrDelete() throws Exception {
        mockMvc.perform(get("/admin/content/series/59/edit")
                        .sessionAttr(SessionKeys.USER, sessionUser(5L, "viewer", "USER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/access-denied?message=*"));

        mockMvc.perform(post("/admin/content/movie/12/delete")
                        .sessionAttr(SessionKeys.USER, sessionUser(5L, "viewer", "USER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/access-denied?message=*"));

        verify(gateway, never()).deleteContent(anyString(), anyString(), any());
        verify(gateway, never()).getSeries(any());
    }

    private ContentCardView contentView(long id, String mediaType, String title) {
        ContentCardView view = new ContentCardView();
        view.setId(id);
        view.setMediaType(mediaType);
        view.setTitle(title);
        view.setOriginalTitle(title + " (original)");
        view.setDescription("Описание " + title);
        view.setReleaseYear(2024);
        view.setCountry("США");
        view.setGenres(java.util.Set.of("Драма"));
        if (ContentCardView.MOVIE.equals(mediaType)) {
            view.setStatus("Вышел");
            view.setDurationMinutes(120);
        } else {
            view.setStatus("Идёт");
            view.setEndYear(2026);
            view.setSeasonsCount(3);
            view.setEpisodesCount(24);
            view.setEpisodeDuration(45);
        }
        return view;
    }
}
