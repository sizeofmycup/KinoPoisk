package com.kinopoisk.catalog.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Хранит загруженные обложки в локальном каталоге и умеет скачивать картинку по ссылке.
 * В базе данных хранится только имя файла, сам файл лежит в {@code app.posters.dir}.
 */
@Service
public class PosterStorage {

    private static final Logger log = LoggerFactory.getLogger(PosterStorage.class);

    public static final long MAX_SIZE_BYTES = 5L * 1024 * 1024;

    private static final String SVG = "image/svg+xml";
    private static final String PNG = "image/png";
    private static final String JPEG = "image/jpeg";
    private static final String GIF = "image/gif";
    private static final String WEBP = "image/webp";

    private final Path root;
    private final HttpClient httpClient;

    public PosterStorage(@Value("${app.posters.dir:./data/posters}") String directory) {
        this.root = Path.of(directory).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException ex) {
            throw new IllegalStateException("Не удалось создать каталог обложек: " + root, ex);
        }
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    /**
     * Сохраняет изображение и возвращает имя файла для сохранения в БД.
     */
    public String store(byte[] data) {
        if (data == null || data.length == 0) {
            throw new IllegalArgumentException("Файл обложки пуст");
        }
        if (data.length > MAX_SIZE_BYTES) {
            throw new IllegalArgumentException("Размер обложки не должен превышать 5 МБ");
        }
        String contentType = detectContentType(data);
        if (contentType == null) {
            throw new IllegalArgumentException("Поддерживаются обложки PNG, JPEG, GIF, WebP и SVG");
        }
        String fileName = UUID.randomUUID() + extension(contentType);
        try {
            Files.write(pathOf(fileName), data, StandardOpenOption.CREATE_NEW);
        } catch (IOException ex) {
            throw new IllegalStateException("Не удалось сохранить обложку", ex);
        }
        log.info("Сохранена обложка {} ({} байт, {})", fileName, data.length, contentType);
        return fileName;
    }

    /**
     * Скачивает картинку по ссылке и сохраняет её локально.
     */
    public String storeFromUrl(String rawUrl) {
        URI uri;
        try {
            uri = URI.create(rawUrl == null ? "" : rawUrl.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Некорректная ссылка на обложку");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            throw new IllegalArgumentException("Ссылка на обложку должна начинаться с http:// или https://");
        }

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "image/*,*/*;q=0.5")
                .GET()
                .build();
        HttpResponse<InputStream> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalArgumentException("Не удалось загрузить обложку по ссылке");
        } catch (IOException ex) {
            throw new IllegalArgumentException("Не удалось загрузить обложку по ссылке: " + ex.getMessage());
        }

        try (InputStream in = response.body()) {
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalArgumentException("Сервер обложки ответил HTTP " + response.statusCode());
            }
            return store(readLimited(in));
        } catch (IOException ex) {
            throw new IllegalArgumentException("Не удалось прочитать изображение по ссылке: " + ex.getMessage());
        }
    }

    public byte[] read(String fileName) {
        Path path = pathOf(fileName);
        if (path == null || !Files.isRegularFile(path)) {
            return null;
        }
        try {
            return Files.readAllBytes(path);
        } catch (IOException ex) {
            log.warn("Не удалось прочитать обложку {}: {}", fileName, ex.getMessage());
            return null;
        }
    }

    public MediaType contentType(String fileName) {
        String lower = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        String type = whenSuffix(lower);
        return type == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.valueOf(type);
    }

    public void delete(String fileName) {
        Path path = pathOf(fileName);
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ex) {
            log.warn("Не удалось удалить обложку {}: {}", fileName, ex.getMessage());
        }
    }

    /**
     * Определяет тип картинки по «магическим» байтам, не доверяя заголовку Content-Type.
     */
    static String detectContentType(byte[] data) {
        if (data == null || data.length < 4) {
            return null;
        }
        if (startsWith(data, new byte[]{(byte) 0x89, 'P', 'N', 'G'})) {
            return PNG;
        }
        if (startsWith(data, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF})) {
            return JPEG;
        }
        if (startsWith(data, new byte[]{'G', 'I', 'F', '8'})) {
            return GIF;
        }
        if (startsWith(data, new byte[]{'R', 'I', 'F', 'F'}) && data.length >= 12
                && new String(data, 8, 4, StandardCharsets.US_ASCII).equals("WEBP")) {
            return WEBP;
        }
        String head = new String(data, 0, Math.min(data.length, 2048), StandardCharsets.UTF_8)
                .replace("\uFEFF", "")
                .trim()
                .toLowerCase(Locale.ROOT);
        if ((head.startsWith("<?xml") || head.startsWith("<svg") || head.startsWith("<!--"))
                && head.contains("<svg")) {
            return SVG;
        }
        return null;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private byte[] readLimited(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = in.read(buffer)) != -1) {
            total += read;
            if (total > MAX_SIZE_BYTES) {
                throw new IllegalArgumentException("Размер обложки не должен превышать 5 МБ");
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private Path pathOf(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return null;
        }
        Path candidate = root.resolve(fileName).normalize();
        return candidate.startsWith(root) && !candidate.equals(root) ? candidate : null;
    }

    private String extension(String contentType) {
        return switch (contentType) {
            case PNG -> ".png";
            case JPEG -> ".jpg";
            case GIF -> ".gif";
            case WEBP -> ".webp";
            case SVG -> ".svg";
            default -> ".bin";
        };
    }

    private String whenSuffix(String fileName) {
        if (fileName.endsWith(".png")) {
            return PNG;
        }
        if (fileName.endsWith(".jpg") || fileName.endsWith(".jpeg")) {
            return JPEG;
        }
        if (fileName.endsWith(".gif")) {
            return GIF;
        }
        if (fileName.endsWith(".webp")) {
            return WEBP;
        }
        if (fileName.endsWith(".svg")) {
            return SVG;
        }
        return null;
    }

    public Optional<Path> root() {
        return Optional.of(root);
    }
}
