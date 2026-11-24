package com.example.eureka.shared.storage;

import com.example.eureka.shared.storage.port.StoragePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Incluye los valores límite del tamaño de imagen del Entregable 04 (Caso 2):
 * 0 bytes (min−), 1 byte (min), 10 MB (max) y 10 MB + 1 byte (max+).
 */
class FileStorageServiceTest {

    private static final int DIEZ_MB = 10 * 1024 * 1024;

    private StoragePort storagePort;
    private FileStorageService service;

    @BeforeEach
    void setUp() {
        storagePort = mock(StoragePort.class);
        when(storagePort.getPublicUrl(anyString()))
                .thenAnswer(inv -> "http://localhost:8080/api/files/view/" + inv.getArgument(0));
        service = new FileStorageService(storagePort);
        ReflectionTestUtils.setField(service, "maxFileSizeMB", 500L);
    }

    @Test
    void subeLaImagenConNombreUnicoYDevuelveSuUrl() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile("file", "Foto Perfil.JPG", "image/jpeg", new byte[]{1, 2});

        String url = service.uploadFile(archivo);

        ArgumentCaptor<String> clave = ArgumentCaptor.forClass(String.class);
        verify(storagePort).store(clave.capture(), any(InputStream.class), eq(2L), eq("image/jpeg"));
        assertThat(clave.getValue()).matches("[0-9a-f-]{36}\\.jpg");
        assertThat(url).isEqualTo("http://localhost:8080/api/files/view/" + clave.getValue());
    }

    @Test
    void rechazaUnArchivoVacio() throws Exception {
        MockMultipartFile vacio = new MockMultipartFile("file", "vacia.jpg", "image/jpeg", new byte[0]);

        assertThatThrownBy(() -> service.uploadFile(vacio)).isInstanceOf(IllegalArgumentException.class);
        verify(storagePort, never()).store(anyString(), any(), anyLong(), any());
    }

    @Test
    void aceptaUnaImagenDeUnByteYDeExactamenteDiezMegas() throws Exception {
        service.uploadFile(new MockMultipartFile("file", "min.png", "image/png", new byte[1]));
        service.uploadFile(new MockMultipartFile("file", "max.png", "image/png", new byte[DIEZ_MB]));

        verify(storagePort).store(anyString(), any(), eq(1L), eq("image/png"));
        verify(storagePort).store(anyString(), any(), eq((long) DIEZ_MB), eq("image/png"));
    }

    @Test
    void rechazaUnaImagenDeDiezMegasMasUnByte() throws Exception {
        MockMultipartFile grande = new MockMultipartFile("file", "grande.png", "image/png", new byte[DIEZ_MB + 1]);

        assertThatThrownBy(() -> service.uploadFile(grande)).isInstanceOf(IllegalArgumentException.class);
        verify(storagePort, never()).store(anyString(), any(), anyLong(), any());
    }

    @Test
    void rechazaTiposNoPermitidos() throws Exception {
        MockMultipartFile ejecutable = new MockMultipartFile("file", "virus.exe", "application/x-msdownload", new byte[]{1});

        assertThatThrownBy(() -> service.uploadFile(ejecutable)).isInstanceOf(IllegalArgumentException.class);
        verify(storagePort, never()).store(anyString(), any(), anyLong(), any());
    }

    @Test
    void guardaComoArchivoUnaImagenEnBase64() throws Exception {
        String dataUrl = "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(new byte[]{1, 2, 3});

        String url = service.storeDataUrl(dataUrl);

        ArgumentCaptor<String> clave = ArgumentCaptor.forClass(String.class);
        verify(storagePort).store(clave.capture(), any(InputStream.class), eq(3L), eq("image/jpeg"));
        assertThat(clave.getValue()).matches("[0-9a-f-]{36}\\.jpg");
        assertThat(url).endsWith("/api/files/view/" + clave.getValue());
    }

    @Test
    void guardaVideosEnBase64ConSuExtension() throws Exception {
        service.storeDataUrl("data:video/mp4;base64," + java.util.Base64.getEncoder().encodeToString(new byte[]{9}));

        ArgumentCaptor<String> clave = ArgumentCaptor.forClass(String.class);
        verify(storagePort).store(clave.capture(), any(InputStream.class), eq(1L), eq("video/mp4"));
        assertThat(clave.getValue()).endsWith(".mp4");
    }

    @Test
    void rechazaBase64InvalidoONoPermitido() throws Exception {
        assertThatThrownBy(() -> service.storeDataUrl("https://ejemplo.com/a.jpg")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.storeDataUrl("data:image/png;base64,")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.storeDataUrl("data:image/png;base64,@@@")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.storeDataUrl("data:text/html;base64,PGgxPg==")).isInstanceOf(IllegalArgumentException.class);
        verify(storagePort, never()).store(anyString(), any(), anyLong(), any());
    }

    @Test
    void eliminaATravesDelPuerto() {
        service.deleteFile("abc.jpg");

        verify(storagePort).delete("abc.jpg");
    }
}
