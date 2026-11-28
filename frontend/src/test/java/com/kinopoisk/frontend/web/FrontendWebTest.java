package com.kinopoisk.frontend.web;

import com.kinopoisk.frontend.client.GatewayClient;
import com.kinopoisk.frontend.dto.AuthResponseView;
import com.kinopoisk.frontend.dto.ContentCardView;
import com.kinopoisk.frontend.dto.ContentPageView;
import com.kinopoisk.frontend.dto.FilterOptionsView;
import com.kinopoisk.frontend.dto.LibraryEntryView;
import com.kinopoisk.frontend.dto.LibraryStatsView;
import com.kinopoisk.frontend.dto.PageView;
import com.kinopoisk.frontend.dto.RatingView;
import com.kinopoisk.frontend.dto.ReviewView;
import com.kinopoisk.frontend.dto.UserView;
import com.kinopoisk.frontend.session.SessionKeys;
import com.kinopoisk.frontend.session.SessionUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@ActiveProfiles("test")
class FrontendWebTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @MockitoBean
    private GatewayClient gateway;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    private ContentCardView contentCard(Long id, String title, String mediaType) {
        ContentCardView content = new ContentCardView();
        content.setId(id);
        content.setTitle(title);
        content.setMediaType(mediaType);
        content.setOriginalTitle(title + " (orig)");
        content.setDescription("Описание " + title);
        content.setReleaseYear(2008);
        content.setEndYear("SERIES".equals(mediaType) ? 2013 : null);
        content.setCountry("США");
        content.setSeasonsCount("SERIES".equals(mediaType) ? 5 : null);
        content.setEpisodesCount("SERIES".equals(mediaType) ? 62 : null);
        content.setDurationMinutes("MOVIE".equals(mediaType) ? 142 : null);
        content.setGenres(new java.util.TreeSet<>(List.of("Драма", "Криминал")));
        return content;
    }

    private ContentPageView contentPage(ContentCardView... items) {
        ContentPageView page = new ContentPageView();
        page.setContent(List.of(items));
        page.setPage(0);
        page.setSize(12);
        page.setTotalElements(items.length);
        page.setTotalPages(1);
        page.setFirst(true);
        page.setLast(true);
        return page;
    }

    private SessionUser sessionUser(long id, String username, String role) {
        UserView user = new UserView();
        user.setId(id);
        user.setUsername(username);
        user.setRole(role);
        return SessionUser.from(user, "test-token");
    }

    @Test
    @DisplayName("Контекст фронтенда загружается")
    void contextLoads() {
        org.assertj.core.api.Assertions.assertThat(context).isNotNull();
    }

    @Test
    @DisplayName("Каталог рендерится для анонимного пользователя и показывает оба типа контента")
    void catalogRenders() throws Exception {
        when(gateway.searchCatalog(any(), any(), any(), any(), any(), any(), any(), anyInt(), anyInt(), any()))
                .thenReturn(contentPage(
                        contentCard(1L, "Во все тяжкие", "SERIES"),
                        contentCard(1L, "Побег из Шоушенка", "MOVIE")));
        when(gateway.getRatings(anyString(), anyList())).thenReturn(Map.of());
        when(gateway.getCatalogFilterOptions(any())).thenReturn(new FilterOptionsView());

        mockMvc.perform(get("/catalog"))
                .andExpect(status().isOk())
                .andExpect(view().name("catalog"))
                .andExpect(model().attributeExists("items", "filters"))
                .andExpect(model().attribute("mediaType", "ALL"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Во все тяжкие")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Побег из Шоушенка")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/poster/series/1?v=2")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/poster/movie/1?v=2")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("value=\"SERIES\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("value=\"MOVIE\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("КиноПоиск")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Мониторинг"))));
    }

    @Test
    @DisplayName("Фильтр типа «Фильмы» оставляет в выдаче только фильмы")
    void moviesCatalogRenders() throws Exception {
        when(gateway.searchCatalog(eq("MOVIE"), any(), any(), any(), any(), any(), any(), anyInt(), anyInt(), any()))
                .thenReturn(contentPage(contentCard(1L, "Побег из Шоушенка", "MOVIE")));
        when(gateway.getRatings(anyString(), anyList())).thenReturn(Map.of());
        when(gateway.getCatalogFilterOptions(eq("MOVIE"))).thenReturn(new FilterOptionsView());

        mockMvc.perform(get("/catalog").param("type", "MOVIE"))
                .andExpect(status().isOk())
                .andExpect(view().name("catalog"))
                .andExpect(model().attribute("mediaType", "MOVIE"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Побег из Шоушенка")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("142 мин")));
    }

    @Test
    @DisplayName("Каталог применяет фильтр поиска и передаёт его в gateway")
    void catalogAppliesSearch() throws Exception {
        when(gateway.searchCatalog(eq("ALL"), eq("тьма"), any(), any(), any(), any(), any(), anyInt(), anyInt(), any()))
                .thenReturn(contentPage(contentCard(2L, "Тьма", "SERIES")));
        when(gateway.getRatings(anyString(), anyList())).thenReturn(Map.of());
        when(gateway.getCatalogFilterOptions(any())).thenReturn(new FilterOptionsView());

        mockMvc.perform(get("/catalog").param("q", "тьма"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("q", "тьма"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Тьма")));
    }

    @Test
    @DisplayName("Страница сериала показывает карточку, отзывы и номер пользователя")
    void seriesDetailRenders() throws Exception {
        when(gateway.getSeries(1L)).thenReturn(Optional.of(contentCard(1L, "Во все тяжкие", "SERIES")));

        RatingView rating = new RatingView();
        rating.setContentId(1L);
        rating.setAverageRating(9.0);
        rating.setReviewsCount(2);
        when(gateway.getRating(eq("SERIES"), eq(1L))).thenReturn(Optional.of(rating));

        ReviewView review = new ReviewView();
        review.setId(10L);
        review.setUserId(5L);
        review.setMediaType("SERIES");
        review.setContentId(1L);
        review.setRating(10);
        review.setText("Отличный сериал!");
        review.setCreatedAt(Instant.now());

        PageView<ReviewView> reviewPage = new PageView<>();
        reviewPage.setContent(List.of(review));
        when(gateway.getReviews(eq("SERIES"), eq(1L), anyInt(), anyInt())).thenReturn(reviewPage);

        LibraryEntryView entry = new LibraryEntryView();
        entry.setId(99L);
        entry.setContentId(1L);
        entry.setContentType("SERIES");
        entry.setStatus("WATCHING");
        entry.setCurrentSeason(2);
        entry.setCurrentEpisode(5);
        when(gateway.getLibraryEntryForContent(anyString(), eq("SERIES"), eq(1L)))
                .thenReturn(Optional.of(entry));
        when(gateway.getMyReview(anyString(), eq("SERIES"), eq(1L))).thenReturn(Optional.of(review));

        mockMvc.perform(get("/series/1").sessionAttr(SessionKeys.USER, sessionUser(5L, "viewer", "USER")))
                .andExpect(status().isOk())
                .andExpect(view().name("content-detail"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Отличный сериал!")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Пользователь #5")));
    }

    @Test
    @DisplayName("Страница фильма открывается по адресу /movies/{id}")
    void movieDetailRenders() throws Exception {
        when(gateway.getMovie(2L)).thenReturn(Optional.of(contentCard(2L, "Крёстный отец", "MOVIE")));
        when(gateway.getRating(eq("MOVIE"), eq(2L))).thenReturn(Optional.empty());
        when(gateway.getReviews(eq("MOVIE"), eq(2L), anyInt(), anyInt())).thenReturn(new PageView<>());

        mockMvc.perform(get("/movies/2"))
                .andExpect(status().isOk())
                .andExpect(view().name("content-detail"))
                .andExpect(model().attribute("mediaType", "MOVIE"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Крёстный отец")));
    }

    @Test
    @DisplayName("Дневник без авторизации перенаправляет на вход")
    void libraryRequiresAuth() throws Exception {
        mockMvc.perform(get("/library"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    @DisplayName("Дневник показывает статистику и записи для вошедшего пользователя")
    void libraryRenders() throws Exception {
        LibraryStatsView stats = new LibraryStatsView();
        stats.setTotal(3);
        stats.setWatching(2);
        when(gateway.getLibraryStats(anyString())).thenReturn(stats);

        LibraryEntryView entry = new LibraryEntryView();
        entry.setId(1L);
        entry.setContentId(1L);
        entry.setContentType("SERIES");
        entry.setStatus("WATCHING");
        entry.setCurrentSeason(2);
        entry.setCurrentEpisode(5);
        entry.setUpdatedAt(Instant.now());

        PageView<LibraryEntryView> page = new PageView<>();
        page.setContent(List.of(entry));
        page.setTotalElements(1);
        page.setTotalPages(1);
        when(gateway.getLibrary(anyString(), any(), anyInt(), anyInt())).thenReturn(page);

        mockMvc.perform(get("/library").sessionAttr(SessionKeys.USER, sessionUser(5L, "viewer", "USER")))
                .andExpect(status().isOk())
                .andExpect(view().name("library"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("S2 E5")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Мой дневник просмотра")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Избранное"))));
    }

    @Test
    @DisplayName("Пункт мониторинга виден только администратору")
    void monitoringVisibleOnlyForAdmin() throws Exception {
        when(gateway.getCatalogFilterOptions(any())).thenReturn(new FilterOptionsView());
        when(gateway.getRatings(anyString(), anyList())).thenReturn(Map.of());
        when(gateway.searchCatalog(any(), any(), any(), any(), any(), any(), any(), anyInt(), anyInt(), any()))
                .thenReturn(contentPage());
        when(gateway.getLibrary(anyString(), any(), anyInt(), anyInt())).thenReturn(new PageView<>());

        mockMvc.perform(get("/catalog").sessionAttr(SessionKeys.USER, sessionUser(1L, "admin", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Мониторинг")));

        mockMvc.perform(get("/catalog").sessionAttr(SessionKeys.USER, sessionUser(5L, "viewer", "USER")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Мониторинг"))));
    }

    @Test
    @DisplayName("Обычному пользователю мониторинг недоступен")
    void monitoringDeniedForRegularUser() throws Exception {
        mockMvc.perform(get("/status").sessionAttr(SessionKeys.USER, sessionUser(5L, "viewer", "USER")))
                .andExpect(status().isOk())
                .andExpect(view().name("access-denied"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Доступ запрещён")));
    }

    @Test
    @DisplayName("Ошибки регистрации показываются красным текстом под полем")
    void registrationShowsFieldErrors() throws Exception {
        String body = """
                {"type":"about:blank","title":"Conflict","status":409,
                 "detail":"Проверьте правильность заполнения полей формы",
                 "fields":{"username":"Имя пользователя уже занято: admin"}}
                """;
        when(gateway.register(anyString(), anyString(), anyString(), any()))
                .thenThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflict",
                        new HttpHeaders(), body.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8));

        mockMvc.perform(post("/register")
                        .param("username", "admin")
                        .param("email", "a@b.c")
                        .param("password", "secret1"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeExists("fieldErrors"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Имя пользователя уже занято: admin")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("field-error")));
    }

    @Test
    @DisplayName("Успешный вход сохраняет пользователя в сессии и ведёт в дневник")
    void loginStoresSession() throws Exception {
        UserView user = new UserView();
        user.setId(5L);
        user.setUsername("viewer");

        AuthResponseView auth = new AuthResponseView();
        auth.setAccessToken("jwt-token");
        auth.setTokenType("Bearer");
        auth.setUser(user);

        when(gateway.login(eq("viewer"), eq("secret"))).thenReturn(auth);

        mockMvc.perform(post("/login").param("username", "viewer").param("password", "secret"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/library"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .request().sessionAttribute(SessionKeys.USER, org.hamcrest.Matchers.notNullValue()));
    }

    @Test
    @DisplayName("Выход очищает сессию")
    void logoutInvalidatesSession() throws Exception {
        mockMvc.perform(post("/logout").sessionAttr(SessionKeys.USER, sessionUser(5L, "viewer", "USER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"));

        mockMvc.perform(get("/logout").sessionAttr(SessionKeys.USER, sessionUser(5L, "viewer", "USER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"));
    }

    @Test
    @DisplayName("Неизвестный адрес возвращает 404 со страницей «Страница не найдена»")
    void unknownPathReturnsNotFound() throws Exception {
        mockMvc.perform(get("/no-such-page"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("not-found"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Страница не найдена")));
    }
}
