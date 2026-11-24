package com.example.eureka.shared.storage.migration;

import com.example.eureka.shared.storage.FileStorageService;
import com.example.eureka.shared.storage.port.StoragePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LegacyMediaMigrationTest {

    private static final String S3 = "https://eureka-conecta-emprende-aws.s3.us-east-2.amazonaws.com/";

    @TempDir
    Path stock;

    private JdbcTemplate jdbc;
    private StoragePort storagePort;
    private FileStorageService fileStorageService;
    private LegacyMediaMigration migration;

    @BeforeEach
    void setUp() {
        jdbc = mock(JdbcTemplate.class);
        storagePort = mock(StoragePort.class);
        fileStorageService = mock(FileStorageService.class);
        when(storagePort.getPublicUrl(anyString())).thenAnswer(inv -> "http://local/api/files/view/" + inv.getArgument(0));
        migration = new LegacyMediaMigration(jdbc, storagePort, fileStorageService, stock.toString());
    }

    @Test
    void copiaSoloLasImagenesDeStockQueFaltan() throws Exception {
        Files.write(stock.resolve("nueva.jpg"), new byte[]{1});
        Files.write(stock.resolve("existente.jpeg"), new byte[]{2});
        Files.writeString(stock.resolve("CREDITOS.md"), "no es imagen");
        when(storagePort.exists("existente.jpeg")).thenReturn(true);

        assertThat(migration.copiarImagenesDeStock()).isEqualTo(1);

        verify(storagePort).store(eq("nueva.jpg"), any(InputStream.class), eq(1L), eq("image/jpeg"));
        verify(storagePort, never()).store(eq("existente.jpeg"), any(), anyLong(), any());
        verify(storagePort, never()).store(eq("CREDITOS.md"), any(), anyLong(), any());
    }

    @Test
    void reescribeLasUrlsDeS3QueTienenArchivoLocal() {
        when(jdbc.queryForList(startsWith("SELECT id, url_archivo"))).thenReturn(List.of(
                Map.of("id", 3, "url_archivo", S3 + "abc.jpg"),
                Map.of("id", 4, "url_archivo", S3 + "perdida.jpg")));
        when(storagePort.exists("abc.jpg")).thenReturn(true);

        assertThat(migration.migrarUrlsDeS3()).isEqualTo(1);

        verify(jdbc).update("UPDATE multimedia SET url_archivo = ? WHERE id = ?", "http://local/api/files/view/abc.jpg", 3);
        verify(jdbc, never()).update(anyString(), eq("http://local/api/files/view/perdida.jpg"), eq(4));
    }

    @Test
    void conviertenLasImagenesBase64EnArchivos() throws Exception {
        when(jdbc.queryForList(startsWith("SELECT id FROM multimedia"), eq(Object.class))).thenReturn(List.of(22));
        when(jdbc.queryForObject(anyString(), eq(String.class), eq(22))).thenReturn("data:image/jpeg;base64,AQID");
        when(fileStorageService.storeDataUrl("data:image/jpeg;base64,AQID")).thenReturn("http://local/api/files/view/x.jpg");

        assertThat(migration.migrarImagenesBase64()).isEqualTo(1);

        verify(jdbc).update("UPDATE multimedia SET url_archivo = ? WHERE id = ?", "http://local/api/files/view/x.jpg", 22);
    }

    @Test
    void reescribeLasUrlsDentroDelJsonDeLasSolicitudes() {
        when(jdbc.queryForList(startsWith("SELECT id_solicitud"))).thenReturn(List.of(Map.of(
                "id_solicitud", 1,
                "propuestos", "{\"multimedia\": [{\"urlArchivo\": \"" + S3 + "abc.jpg\"}]}",
                "originales", "{}")));

        assertThat(migration.migrarUrlsEnSolicitudes()).isEqualTo(1);

        verify(jdbc).update(startsWith("UPDATE solicitudes_aprobacion"),
                eq("{\"multimedia\": [{\"urlArchivo\": \"http://local/api/files/view/abc.jpg\"}]}"), eq("{}"), eq(1));
    }
}
