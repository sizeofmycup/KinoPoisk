package com.kinopoisk.user.service;

import com.kinopoisk.user.domain.Role;
import com.kinopoisk.user.domain.User;
import com.kinopoisk.user.dto.AuthResponse;
import com.kinopoisk.user.dto.LoginRequest;
import com.kinopoisk.user.dto.RegisterRequest;
import com.kinopoisk.user.dto.UpdateProfileRequest;
import com.kinopoisk.user.dto.UserDto;
import com.kinopoisk.user.exception.ConflictException;
import com.kinopoisk.user.exception.FieldValidationException;
import com.kinopoisk.user.exception.InvalidCredentialsException;
import com.kinopoisk.user.exception.NotFoundException;
import com.kinopoisk.user.repository.UserRepository;
import com.kinopoisk.user.security.JwtTokenProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    public UserService(UserRepository repository, PasswordEncoder passwordEncoder, JwtTokenProvider tokenProvider) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase();

        if (repository.existsByUsername(username)) {
            throw new FieldValidationException("username", "Имя пользователя уже занято: " + username);
        }
        if (repository.existsByEmail(email)) {
            throw new FieldValidationException("email", "Email уже зарегистрирован: " + email);
        }

        Instant now = Instant.now();
        User user = User.builder()
                .username(username)
                .email(email)
                .passwordHash(passwordEncoder.encode(request.password()))
                .displayName(request.displayName() == null || request.displayName().isBlank()
                        ? username
                        : request.displayName().trim())
                .role(Role.USER)
                .enabled(true)
                .createdAt(now)
                .updatedAt(now)
                .build();

        User saved = repository.save(user);
        log.info("Зарегистрирован новый пользователь id={} username={}", saved.getId(), saved.getUsername());

        return buildAuthResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String login = request.username().trim();
        User user = repository.findByUsernameOrEmail(login, login.toLowerCase())
                .orElseThrow(() -> new InvalidCredentialsException("Неверное имя пользователя или пароль"));

        if (!user.isEnabled()) {
            throw new InvalidCredentialsException("Учётная запись отключена");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Неверное имя пользователя или пароль");
        }

        log.info("Успешный вход пользователя id={} username={}", user.getId(), user.getUsername());
        return buildAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public UserDto getById(Long id) {
        return UserDto.from(findUser(id));
    }

    @Transactional
    public UserDto updateProfile(Long id, UpdateProfileRequest request) {
        User user = findUser(id);

        if (request.displayName() != null) {
            user.setDisplayName(request.displayName().trim());
        }
        if (request.bio() != null) {
            user.setBio(request.bio().trim());
        }
        if (request.email() != null && !request.email().isBlank()) {
            String email = request.email().trim().toLowerCase();
            if (!email.equals(user.getEmail()) && repository.existsByEmail(email)) {
                throw new ConflictException("Email уже зарегистрирован: " + email);
            }
            user.setEmail(email);
        }
        user.setUpdatedAt(Instant.now());

        User saved = repository.save(user);
        log.info("Обновлён профиль пользователя id={}", saved.getId());
        return UserDto.from(saved);
    }

    private User findUser(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Пользователь не найден: id=" + id));
    }

    private AuthResponse buildAuthResponse(User user) {
        String token = tokenProvider.generateToken(user);
        return new AuthResponse(token, "Bearer", tokenProvider.getExpirationSeconds(), UserDto.from(user));
    }
}
