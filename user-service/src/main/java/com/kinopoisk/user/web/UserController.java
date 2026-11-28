package com.kinopoisk.user.web;

import com.kinopoisk.user.dto.AuthResponse;
import com.kinopoisk.user.dto.LoginRequest;
import com.kinopoisk.user.dto.RegisterRequest;
import com.kinopoisk.user.dto.UpdateProfileRequest;
import com.kinopoisk.user.dto.UserDto;
import com.kinopoisk.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Пользователи", description = "Регистрация, аутентификация и профили")
public class UserController {

    private static final String USER_ID_HEADER = "X-User-Id";

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    @Operation(summary = "Регистрация нового пользователя")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Вход по логину/email и паролю, возвращает JWT")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(userService.login(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Профиль текущего пользователя",
            security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<UserDto> me(@RequestHeader(USER_ID_HEADER) Long userId) {
        return ResponseEntity.ok(userService.getById(userId));
    }

    @PutMapping("/me")
    @Operation(summary = "Обновление профиля текущего пользователя",
            security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<UserDto> updateMe(@RequestHeader(USER_ID_HEADER) Long userId,
                                           @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(userService.updateProfile(userId, request));
    }
}
