package com.kinopoisk.user.service;

import com.kinopoisk.user.dto.AuthResponse;
import com.kinopoisk.user.dto.LoginRequest;
import com.kinopoisk.user.dto.RegisterRequest;
import com.kinopoisk.user.dto.UpdateProfileRequest;
import com.kinopoisk.user.dto.UserDto;
import com.kinopoisk.user.exception.FieldValidationException;
import com.kinopoisk.user.exception.InvalidCredentialsException;
import com.kinopoisk.user.exception.NotFoundException;
import com.kinopoisk.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class UserServiceIntegrationTest {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void clean() {
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Регистрация создаёт пользователя и возвращает JWT")
    void registerCreatesUserAndToken() {
        AuthResponse response = userService.register(
                new RegisterRequest("alice", "alice@example.com", "secret123", "Алиса"));

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.user().username()).isEqualTo("alice");
        assertThat(response.user().displayName()).isEqualTo("Алиса");
        assertThat(userRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Повторная регистрация с тем же username даёт ошибку по полю username")
    void registerDuplicateUsernameThrows() {
        userService.register(new RegisterRequest("bob", "bob@example.com", "secret123", null));

        assertThatThrownBy(() -> userService.register(
                new RegisterRequest("bob", "other@example.com", "secret123", null)))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("уже занято")
                .extracting("field")
                .isEqualTo("username");
    }

    @Test
    @DisplayName("Повторная регистрация с тем же email даёт ошибку по полю email")
    void registerDuplicateEmailThrows() {
        userService.register(new RegisterRequest("bob", "bob@example.com", "secret123", null));

        assertThatThrownBy(() -> userService.register(
                new RegisterRequest("other", "bob@example.com", "secret123", null)))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("уже зарегистрирован")
                .extracting("field")
                .isEqualTo("email");
    }

    @Test
    @DisplayName("Логин работает и по username, и по email")
    void loginByUsernameAndEmail() {
        userService.register(new RegisterRequest("carol", "carol@example.com", "secret123", null));

        AuthResponse byUsername = userService.login(new LoginRequest("carol", "secret123"));
        AuthResponse byEmail = userService.login(new LoginRequest("carol@example.com", "secret123"));

        assertThat(byUsername.accessToken()).isNotBlank();
        assertThat(byEmail.user().id()).isEqualTo(byUsername.user().id());
    }

    @Test
    @DisplayName("Неверный пароль даёт ошибку аутентификации")
    void loginWrongPasswordThrows() {
        userService.register(new RegisterRequest("dave", "dave@example.com", "secret123", null));

        assertThatThrownBy(() -> userService.login(new LoginRequest("dave", "wrong")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    @DisplayName("Обновление профиля меняет displayName, bio и email")
    void updateProfileChangesFields() {
        AuthResponse registered = userService.register(
                new RegisterRequest("eve", "eve@example.com", "secret123", null));

        UserDto updated = userService.updateProfile(registered.user().id(),
                new UpdateProfileRequest("Ева", "Люблю сериалы", "eve.new@example.com"));

        assertThat(updated.displayName()).isEqualTo("Ева");
        assertThat(updated.bio()).isEqualTo("Люблю сериалы");
        assertThat(updated.email()).isEqualTo("eve.new@example.com");
    }

    @Test
    @DisplayName("Поиск несуществующего пользователя даёт 404-ошибку")
    void getUnknownUserThrows() {
        assertThatThrownBy(() -> userService.getById(99999L))
                .isInstanceOf(NotFoundException.class);
    }
}
