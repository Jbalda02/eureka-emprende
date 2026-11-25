package com.example.eureka.perfil.application.service;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.auth.port.out.IUserRepository;
import com.example.eureka.perfil.infrastructure.dto.response.FotoPerfilDTO;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.storage.FileStorageService;
import com.example.eureka.shared.storage.imagen.ProcesadorImagen;
import com.example.eureka.shared.storage.imagen.ProcesadorImagen.ImagenProcesada;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Carga, reemplazo y borrado de la foto de perfil (RF-01) sin archivos huérfanos. Valores límite del
 * tamaño del Entregable 04, Caso 2 (0 B, 1 KB, 10 240 KB, 10 241 KB).
 */
@ExtendWith(MockitoExtension.class)
class FotoPerfilServiceImplTest {

    private static final Instant AHORA = Instant.parse("2026-11-24T15:00:00Z");
    private static final int KB = 1024;

    @Mock
    private IUserRepository usuarios;
    @Mock
    private FileStorageService almacenamiento;
    @Mock
    private ProcesadorImagen procesador;

    private FotoPerfilServiceImpl servicio;
    private Usuarios usuario;

    @BeforeEach
    void setUp() {
        servicio = new FotoPerfilServiceImpl(usuarios, almacenamiento, procesador, Clock.fixed(AHORA, ZoneOffset.UTC));
        usuario = new Usuarios();
        usuario.setId(7);
    }

    // ---------------------------------------------------------------- cargar y reemplazar

    @Test
    void cargarLaPrimeraFotoGuardaFotoYMiniaturaYDevuelveUrlsFirmadas() throws IOException {
        preparar("privado-foto.jpg", "privado-mini.jpg");

        FotoPerfilDTO dto = servicio.cargar(7, foto(5 * KB, "image/jpeg"));

        assertThat(usuario.getFotoPerfil()).isEqualTo("privado-foto.jpg");
        assertThat(usuario.getFotoMiniatura()).isEqualTo("privado-mini.jpg");
        assertThat(usuario.getFechaActualizacionFoto()).isEqualTo(AHORA);
        assertThat(dto.getFotoUrl()).isEqualTo("firmada:privado-foto.jpg");
        assertThat(dto.getFotoMiniaturaUrl()).isEqualTo("firmada:privado-mini.jpg");
        assertThat(dto.getFotoUrlExpiraEn()).isEqualTo(AHORA.plus(Duration.ofMinutes(15)));
        verify(almacenamiento, never()).deleteFile(anyString());
    }

    @Test
    void reemplazarLaFotoBorraLosArchivosAnterioresDespuesDeGuardarEnLaBase() throws IOException {
        usuario.setFotoPerfil("privado-vieja.jpg");
        usuario.setFotoMiniatura("privado-vieja-mini.jpg");
        preparar("privado-nueva.jpg", "privado-nueva-mini.jpg");

        servicio.cargar(7, foto(5 * KB, "image/png"));

        InOrder orden = inOrder(usuarios, almacenamiento);
        orden.verify(usuarios).save(usuario);
        orden.verify(almacenamiento).deleteFile("privado-vieja.jpg");
        orden.verify(almacenamiento).deleteFile("privado-vieja-mini.jpg");
        assertThat(usuario.getFotoPerfil()).isEqualTo("privado-nueva.jpg");
    }

    @Test
    void siFallaLaBaseSeBorranLosArchivosNuevosYSeConservaLaFotoAnterior() throws IOException {
        usuario.setFotoPerfil("privado-vieja.jpg");
        usuario.setFotoMiniatura("privado-vieja-mini.jpg");
        when(usuarios.findById(7)).thenReturn(Optional.of(usuario));
        when(procesador.procesarFotoPerfil(any())).thenReturn(new ImagenProcesada(new byte[]{1}, new byte[]{2}, "image/jpeg"));
        when(almacenamiento.guardarPrivado(any(), eq("image/jpeg"))).thenReturn("privado-nueva.jpg", "privado-nueva-mini.jpg");
        when(usuarios.save(any())).thenThrow(new IllegalStateException("base caída"));

        assertThatThrownBy(() -> servicio.cargar(7, foto(5 * KB, "image/jpeg"))).isInstanceOf(IllegalStateException.class);

        verify(almacenamiento).deleteFile("privado-nueva.jpg");
        verify(almacenamiento).deleteFile("privado-nueva-mini.jpg");
        verify(almacenamiento, never()).deleteFile("privado-vieja.jpg");
        verify(almacenamiento, never()).deleteFile("privado-vieja-mini.jpg");
    }

    @Test
    void siFallaGuardarLaMiniaturaSeBorraLaFotoYaGuardada() throws IOException {
        when(usuarios.findById(7)).thenReturn(Optional.of(usuario));
        when(procesador.procesarFotoPerfil(any())).thenReturn(new ImagenProcesada(new byte[]{1}, new byte[]{2}, "image/jpeg"));
        when(almacenamiento.guardarPrivado(any(), any())).thenReturn("privado-nueva.jpg").thenThrow(new IOException("disco lleno"));

        assertThatThrownBy(() -> servicio.cargar(7, foto(5 * KB, "image/jpeg")))
                .isInstanceOf(java.io.UncheckedIOException.class);

        verify(almacenamiento).deleteFile("privado-nueva.jpg");
        verify(usuarios, never()).save(any());
    }

    @Test
    void siElBorradoDeLaFotoAnteriorFallaLaCargaIgualTerminaBien() throws IOException {
        usuario.setFotoPerfil("privado-vieja.jpg");
        preparar("privado-nueva.jpg", "privado-nueva-mini.jpg");
        org.mockito.Mockito.doThrow(new java.io.UncheckedIOException(new IOException("bloqueado")))
                .when(almacenamiento).deleteFile("privado-vieja.jpg");

        FotoPerfilDTO dto = servicio.cargar(7, foto(5 * KB, "image/jpeg"));

        assertThat(dto.getFotoUrl()).isEqualTo("firmada:privado-nueva.jpg");
    }

    // ---------------------------------------------------------------- validaciones (Entregable 04, Caso 2)

    @Test
    void unaFotoDeCeroBytesSeRechazaSinGuardarNada() {
        assertThatThrownBy(() -> servicio.cargar(7, foto(0, "image/jpeg")))
                .isInstanceOf(BusinessException.class)
                .hasMessage(FotoPerfilServiceImpl.MENSAJE_VACIA);
        verifyNoInteractions(almacenamiento, procesador);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 5 * 1024, 10_239, 10_240})
    void unaFotoDe1KbA10240KbSeAcepta(int kilobytes) throws IOException {
        preparar("privado-foto.jpg", "privado-mini.jpg");

        assertThat(servicio.cargar(7, foto(kilobytes * KB, "image/jpeg")).getFotoUrl()).isNotNull();
    }

    @Test
    void unaFotoDe10241KbSeRechazaCon413() {
        assertThatThrownBy(() -> servicio.cargar(7, foto(10_241 * KB, "image/jpeg")))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(413);
                    assertThat(e.getCodigo()).isEqualTo("ARCHIVO_DEMASIADO_GRANDE");
                    assertThat(e.getMessage()).isEqualTo(FotoPerfilServiceImpl.MENSAJE_GRANDE);
                });
        verifyNoInteractions(almacenamiento, procesador);
    }

    @ParameterizedTest
    @ValueSource(strings = {"image/gif", "image/svg+xml", "application/pdf", "video/mp4"})
    void unTipoQueNoEsJpegNiPngSeRechaza(String tipo) {
        assertThatThrownBy(() -> servicio.cargar(7, foto(5 * KB, tipo)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(FotoPerfilServiceImpl.MENSAJE_TIPO);
        verifyNoInteractions(almacenamiento);
    }

    @Test
    void sinUsuarioDevuelve401() {
        assertThatThrownBy(() -> servicio.cargar(null, foto(5 * KB, "image/jpeg")))
                .isInstanceOf(NoAutenticadoException.class);
    }

    // ---------------------------------------------------------------- eliminar y obtener

    @Test
    void eliminarLimpiaLaBaseYBorraLosDosArchivos() {
        usuario.setFotoPerfil("privado-foto.jpg");
        usuario.setFotoMiniatura("privado-mini.jpg");
        when(usuarios.findById(7)).thenReturn(Optional.of(usuario));

        servicio.eliminar(7);

        assertThat(usuario.getFotoPerfil()).isNull();
        assertThat(usuario.getFotoMiniatura()).isNull();
        InOrder orden = inOrder(usuarios, almacenamiento);
        orden.verify(usuarios).save(usuario);
        orden.verify(almacenamiento).deleteFile("privado-foto.jpg");
        orden.verify(almacenamiento).deleteFile("privado-mini.jpg");
    }

    @Test
    void eliminarSinFotoNoHaceNada() {
        when(usuarios.findById(7)).thenReturn(Optional.of(usuario));

        servicio.eliminar(7);

        verify(usuarios, never()).save(any());
        verifyNoInteractions(almacenamiento);
    }

    @Test
    void sinFotoLasUrlsSonNulas() {
        when(usuarios.findById(7)).thenReturn(Optional.of(usuario));

        FotoPerfilDTO dto = servicio.obtener(7);

        assertThat(dto.getFotoUrl()).isNull();
        assertThat(dto.getFotoMiniaturaUrl()).isNull();
        assertThat(dto.getFotoUrlExpiraEn()).isNull();
    }

    // ---------------------------------------------------------------- utilidades

    private void preparar(String claveFoto, String claveMiniatura) throws IOException {
        when(usuarios.findById(7)).thenReturn(Optional.of(usuario));
        when(procesador.procesarFotoPerfil(any())).thenReturn(new ImagenProcesada(new byte[]{1}, new byte[]{2}, "image/jpeg"));
        when(almacenamiento.guardarPrivado(any(), any())).thenReturn(claveFoto, claveMiniatura);
        when(usuarios.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(almacenamiento.getSignedUrl(anyString(), any())).thenAnswer(inv -> "firmada:" + inv.getArgument(0));
    }

    private static MockMultipartFile foto(int bytes, String tipo) {
        return new MockMultipartFile("foto", "foto.jpg", tipo, new byte[bytes]);
    }
}
