package com.example.eureka.shared.storage.adapter;

import com.example.eureka.shared.storage.SignedUrlService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.Resource;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalFileSystemStorageAdapterTest {

    @TempDir
    Path root;

    private LocalFileSystemStorageAdapter adapter;

    @BeforeEach
    void setUp() throws Exception {
        adapter = new LocalFileSystemStorageAdapter(root.toString(), "http://localhost:8080/",
                new SignedUrlService("secreto-de-prueba"));
    }

    @Test
    void guardaCargaYEliminaUnArchivo() throws Exception {
        byte[] contenido = "imagen".getBytes(StandardCharsets.UTF_8);

        adapter.store("abc-123.jpg", new ByteArrayInputStream(contenido), contenido.length, "image/jpeg");

        assertThat(adapter.exists("abc-123.jpg")).isTrue();
        Optional<Resource> cargado = adapter.load("abc-123.jpg");
        assertThat(cargado).isPresent();
        assertThat(cargado.get().getContentAsByteArray()).isEqualTo(contenido);

        adapter.delete("abc-123.jpg");

        assertThat(adapter.exists("abc-123.jpg")).isFalse();
        assertThat(adapter.load("abc-123.jpg")).isEmpty();
    }

    @Test
    void reemplazaUnArchivoExistenteSinDejarTemporales() throws Exception {
        adapter.store("a.png", new ByteArrayInputStream(new byte[]{1}), 1, "image/png");
        adapter.store("a.png", new ByteArrayInputStream(new byte[]{2, 3}), 2, "image/png");

        assertThat(Files.readAllBytes(root.resolve("a.png"))).containsExactly(2, 3);
        try (var archivos = Files.list(root)) {
            assertThat(archivos).containsExactly(root.resolve("a.png"));
        }
    }

    @Test
    void eliminarUnArchivoInexistenteNoFalla() {
        adapter.delete("no-existe.jpg");
        assertThat(adapter.exists("no-existe.jpg")).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"../secreto.txt", "..\\secreto.txt", "sub/archivo.jpg", "/etc/passwd", ".oculto", ""})
    void rechazaNombresQueSalenDelDirectorio(String clave) {
        assertThatThrownBy(() -> adapter.store(clave, new ByteArrayInputStream(new byte[]{1}), 1, "image/jpeg"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(adapter.load(clave)).isEmpty();
        assertThat(adapter.exists(clave)).isFalse();
    }

    @Test
    void construyeLaUrlPublicaSinDobleBarra() {
        assertThat(adapter.getPublicUrl("abc-123.jpg"))
                .isEqualTo("http://localhost:8080/api/files/view/abc-123.jpg");
    }

    @Test
    void construyeUnaUrlFirmadaVerificable() {
        String url = adapter.getSignedUrl("abc-123.pdf", Duration.ofMinutes(5));

        assertThat(url).startsWith("http://localhost:8080/api/files/signed/abc-123.pdf?expires=");
        assertThat(url).contains("&signature=");
    }
}
