# KinoPoisk

Микросервисная платформа-дневник для фильмов и сериалов на Spring Boot.

## Состав проекта

| Сервис | Порт | Назначение |
|---|---:|---|
| `discovery-server` | 8761 | Eureka Service Discovery |
| `config-server` | 8888 | Spring Cloud Config Server (native config) |
| `api-gateway` | 8081 | Spring Cloud Gateway, маршрутизация и JWT-проверка |
| `user-service` | 8082 | Пользователи и аутентификация |
| `catalog-service` | 8083 | Каталог фильмов/сериалов и постеры |
| `library-service` | 8084 | Библиотека пользователя |
| `review-service` | 8085 | Отзывы и оценки |
| `frontend` | 8080 | Веб-интерфейс (Thymeleaf) |

Инфраструктура: PostgreSQL (4 базы), Flyway миграции, Eureka, Config Server, Gateway.

## Быстрый запуск в Docker (рекомендуется для хостинга)

### Требования

- Docker Engine + Docker Compose v2
- Свободные порты `8080`, `8081` (и опционально `8761`, `8888`, `5432`)

### 1. Подготовка переменных окружения

```bash
cp .env.example .env
```

Отредактируйте `.env` перед деплоем:

- `DB_PASSWORD` — пароль PostgreSQL.
- `JWT_SECRET` — длинный случайный секрет (минимум 32 символа).
- `CORS_ALLOWED_ORIGIN_PATTERNS` — публичный origin фронтенда, например `https://kino.example.com`.

### 2. Сборка и запуск

```bash
docker compose up -d --build
```

Первый запуск может занять несколько минут: Maven собирает все модули внутри Docker.

### 3. Проверка

- Веб-интерфейс: `http://<host>:8080`
- API Gateway: `http://<host>:8081`
- Eureka: `http://<host>:8761`
- Config Server: `http://<host>:8888`

Логи:

```bash
docker compose logs -f
docker compose logs -f frontend api-gateway
```

Остановка:

```bash
docker compose down
```

Остановка с удалением данных PostgreSQL и постеров:

```bash
docker compose down -v
```

## Переменные окружения

| Переменная | По умолчанию | Описание |
|---|---|---|
| `DB_USER` | `postgres` | Пользователь PostgreSQL |
| `DB_PASSWORD` | `postgres` | Пароль PostgreSQL |
| `POSTGRES_PORT` | `5432` | Внешний порт PostgreSQL |
| `JWT_SECRET` | dev-значение | Секрет для JWT (обязательно сменить в production) |
| `CORS_ALLOWED_ORIGIN_PATTERNS` | `http://localhost:8080` | Разрешённые origin для Gateway CORS |
| `FRONTEND_PORT` | `8080` | Внешний порт фронтенда |
| `GATEWAY_PORT` | `8081` | Внешний порт API Gateway |
| `DISCOVERY_PORT` | `8761` | Внешний порт Eureka |
| `CONFIG_PORT` | `8888` | Внешний порт Config Server |
| `JAVA_OPTS` | `-Xms128m -Xmx384m` | JVM опции для сервисов |

## Деплой на VPS/хостинг

1. Установите Docker и Docker Compose на сервер.
2. Склонируйте/скопируйте проект на сервер.
3. Создайте `.env` из `.env.example` и задайте production-значения.
4. Откройте в firewall только нужные порты (обычно `80/443`, а `8080/8081` оставьте за reverse proxy).
5. Настройте reverse proxy (Nginx/Caddy/Traefik) на `frontend:8080`.

Пример Nginx:

```nginx
server {
    listen 80;
    server_name kino.example.com;

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

Для HTTPS используйте Caddy или certbot/nginx-proxy. При работе за reverse proxy приложения уже настроены на `server.forward-headers-strategy=framework`.

## Локальная разработка без Docker

Требования: Java 17, Maven (или `./mvnw`), PostgreSQL.

1. Создайте базы: `kinopoisk_users`, `kinopoisk_catalog`, `kinopoisk_library`, `kinopoisk_reviews`.
2. При необходимости задайте env vars: `DB_USER`, `DB_PASSWORD`, `*_DB_URL`, `JWT_SECRET`.
3. Соберите проект:

```bash
./mvnw clean package -DskipTests
```

4. Запустите сервисы в порядке: `discovery-server` -> `config-server` -> бизнес-сервисы -> `api-gateway` -> `frontend`.

Для Windows есть legacy-скрипт `run-all.ps1`.

## Структура данных

- Схемы БД создаются Flyway миграциями в `*/src/main/resources/db/migration`.
- SQL-дампы в корне (`kinopoisk_*.sql`) — экспортированные снимки; для обычного запуска они не нужны.
- Постеры каталога сохраняются в `POSTERS_DIR` (в Docker — volume `posters_data`).

## Production checklist

- Смените `JWT_SECRET` и `DB_PASSWORD`.
- Ограничьте `CORS_ALLOWED_ORIGIN_PATTERNS` конкретным доменом.
- Не публикуйте наружу порты PostgreSQL, Eureka, Config Server и внутренних сервисов без необходимости.
- Настройте HTTPS через reverse proxy.
- Настройте резервное копирование volume `postgres_data` и `posters_data`.
- Настройте мониторинг/логирование на уровне хостинга (actuator endpoints уже включены).
