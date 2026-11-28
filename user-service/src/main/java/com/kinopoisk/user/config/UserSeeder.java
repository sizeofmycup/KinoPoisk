package com.kinopoisk.user.config;

import com.kinopoisk.user.domain.Role;
import com.kinopoisk.user.domain.User;
import com.kinopoisk.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;

/**
 * Создаёт демонстрационные учётные записи: администратора и обычных пользователей.
 * Учётные данные выдаются пользователю в отчёте, пароли хранятся в виде BCrypt-хэшей.
 */
@Configuration
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class UserSeeder {

    private static final Logger log = LoggerFactory.getLogger(UserSeeder.class);

    @Bean
    public ApplicationRunner seedUsers(UserRepository repository, PasswordEncoder passwordEncoder) {
        return args -> {
            List<SeedUser> seedUsers = List.of(
                    new SeedUser("admin", "admin@kinopoisk.local", "Admin123!", Role.ADMIN, "Администратор"),
                    new SeedUser("demo", "demo@kinopoisk.local", "Demo123!", Role.USER, "Демо-пользователь"),
                    new SeedUser("zritel1", "zritel1@kinopoisk.local", "Review123!", Role.USER, "Зритель 1"),
                    new SeedUser("zritel2", "zritel2@kinopoisk.local", "Review123!", Role.USER, "Зритель 2"),
                    new SeedUser("zritel3", "zritel3@kinopoisk.local", "Review123!", Role.USER, "Зритель 3")
            );

            int created = 0;
            for (SeedUser seed : seedUsers) {
                if (repository.existsByUsername(seed.username())) {
                    continue;
                }
                Instant now = Instant.now();
                repository.save(User.builder()
                        .username(seed.username())
                        .email(seed.email())
                        .passwordHash(passwordEncoder.encode(seed.password()))
                        .displayName(seed.displayName())
                        .role(seed.role())
                        .enabled(true)
                        .createdAt(now)
                        .updatedAt(now)
                        .build());
                created++;
            }
            log.info("Демо-пользователи синхронизированы, создано: {}, всего в базе: {}",
                    created, repository.count());
        };
    }

    private record SeedUser(String username, String email, String password, Role role, String displayName) {
    }
}
