package com.example.eureka.shared.storage.adapter;

import com.example.eureka.shared.storage.SignedUrlService;
import com.example.eureka.shared.storage.port.StoragePort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Adaptador que persiste los archivos en el disco del servidor institucional (RF-24).
 */
@Slf4j
@Component
public class LocalFileSystemStorageAdapter implements StoragePort {

    /** Sólo nombres planos (UUID + extensión): impide rutas como ../../etc/passwd */
    private static final Pattern VALID_KEY = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._-]{0,254}$");

    private final Path rootDir;
    private final String publicBaseUrl;
    private final SignedUrlService signedUrlService;

    public LocalFileSystemStorageAdapter(@Value("${storage.local.root-dir:./uploads}") String rootDir,
                                         @Value("${storage.public-base-url:http://localhost:8080}") String publicBaseUrl,
                                         SignedUrlService signedUrlService) throws IOException {
        this.rootDir = Paths.get(rootDir).toAbsolutePath().normalize();
        this.publicBaseUrl = publicBaseUrl.endsWith("/")
                ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1) : publicBaseUrl;
        this.signedUrlService = signedUrlService;
        Files.createDirectories(this.rootDir);
        log.info("Almacenamiento local en {}", this.rootDir);
    }

    @Override
    public void store(String key, InputStream content, long size, String contentType) throws IOException {
        Path target = resolve(key);
        // Escribir primero a un temporal y luego mover, para no dejar archivos a medio copiar
        Path temp = Files.createTempFile(rootDir, ".upload-", ".tmp");
        try {
            Files.copy(content, temp, StandardCopyOption.REPLACE_EXISTING);
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @Override
    public Optional<Resource> load(String key) {
        if (!isValidKey(key)) {
            return Optional.empty();
        }
        Path path = resolve(key);
        return Files.isRegularFile(path) ? Optional.of(new PathResource(path)) : Optional.empty();
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo eliminar el archivo " + key, e);
        }
    }

    @Override
    public boolean exists(String key) {
        return isValidKey(key) && Files.isRegularFile(resolve(key));
    }

    @Override
    public String getPublicUrl(String key) {
        resolve(key);
        return publicBaseUrl + "/api/files/view/" + key;
    }

    @Override
    public String getSignedUrl(String key, Duration ttl) {
        resolve(key);
        long expires = signedUrlService.expiresAt(ttl);
        return publicBaseUrl + "/api/files/signed/" + key
                + "?expires=" + expires + "&signature=" + signedUrlService.sign(key, expires);
    }

    private boolean isValidKey(String key) {
        return key != null && VALID_KEY.matcher(key).matches() && !key.contains("..");
    }

    private Path resolve(String key) {
        if (!isValidKey(key)) {
            throw new IllegalArgumentException("Nombre de archivo no válido: " + key);
        }
        Path path = rootDir.resolve(key).normalize();
        if (!path.getParent().equals(rootDir)) {
            throw new IllegalArgumentException("Nombre de archivo no válido: " + key);
        }
        return path;
    }
}
