package com.example.eureka.asistente.application.service;

import com.example.eureka.asistente.domain.model.Conversacion;
import com.example.eureka.asistente.domain.model.MensajeAsistente;
import com.example.eureka.asistente.infrastructure.dto.request.EnviarMensajeRequestDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.RespuestaChatDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.UsoDTO;
import com.example.eureka.asistente.port.out.IConversacionRepository;
import com.example.eureka.asistente.port.out.IMensajeAsistenteRepository;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.consentimiento.domain.exception.ConsentimientoRequeridoException;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.ia.domain.model.ConsumoIa;
import com.example.eureka.ia.domain.model.ModuloIa;
import com.example.eureka.ia.domain.model.OrigenRespuestaIa;
import com.example.eureka.ia.domain.model.ResultadoIa;
import com.example.eureka.ia.domain.model.RolMensajeIa;
import com.example.eureka.ia.domain.model.SolicitudAsistenteIa;
import com.example.eureka.ia.domain.model.TipoFallaIa;
import com.example.eureka.ia.port.in.ContextoIaService;
import com.example.eureka.ia.port.in.ServicioIa;
import com.example.eureka.ia.port.out.IConsumoIaRepository;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static com.example.eureka.ia.soporte.ContextosDePrueba.basico;
import static com.example.eureka.ia.soporte.ContextosDePrueba.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Asistente: conversación (RF-18), datos del propio usuario (RF-19), historial (RF-20), límite (RF-21),
 * preguntas sugeridas (RF-22), consentimiento (RF-38) y respuesta degradada (RF-15)
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AsistenteServiceImplTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T15:00:00Z");
    private static final int LIMITE = 30;

    @Mock
    private IConversacionRepository conversaciones;
    @Mock
    private IMensajeAsistenteRepository mensajes;
    @Mock
    private IEmprendimientosRepository emprendimientos;
    @Mock
    private IConsumoIaRepository consumos;
    @Mock
    private ContextoIaService contextoIaService;
    @Mock
    private ServicioIa servicioIa;

    private AsistenteServiceImpl servicio;
    private final AtomicLong ids = new AtomicLong(40);

    @BeforeEach
    void setUp() {
        when(conversaciones.save(any())).thenAnswer(inv -> {
            Conversacion c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(5L);
            }
            return c;
        });
        when(mensajes.save(any())).thenAnswer(inv -> {
            MensajeAsistente m = inv.getArgument(0);
            m.setId(ids.incrementAndGet());
            return m;
        });
        when(contextoIaService.contextoDeUsuario(eq(7), any())).thenReturn(usuario(basico()));
        when(servicioIa.responderAsistente(eq(7), any(), any())).thenReturn(
                new ResultadoIa<>("Llevas 161 visualizaciones.", OrigenRespuestaIa.IA, false, null, null, "anthropic", "claude-opus-5-5"));
        usados(0);
        servicio = servicio(LIMITE);
    }

    @Test
    void elPrimerMensajeCreaLaConversacionYGuardaAmbosMensajes() {
        RespuestaChatDTO r = servicio.enviar(7, new EnviarMensajeRequestDTO("  ¿Cómo van mis visualizaciones?  ", null, null));

        assertThat(r.idConversacion()).isEqualTo(5L);
        assertThat(r.mensajeUsuario().contenido()).isEqualTo("¿Cómo van mis visualizaciones?");
        assertThat(r.mensajeUsuario().rol()).isEqualTo("USUARIO");
        assertThat(r.respuesta().rol()).isEqualTo("ASISTENTE");
        assertThat(r.respuesta().origen()).isEqualTo("IA");
        assertThat(r.respuesta().degradado()).isFalse();
        assertThat(r.mensajeContingencia()).isNull();
        assertThat(r.uso().limite()).isEqualTo(LIMITE);
        ArgumentCaptor<Conversacion> conversacion = ArgumentCaptor.forClass(Conversacion.class);
        verify(conversaciones).save(conversacion.capture());
        assertThat(conversacion.getValue().getIdUsuario()).isEqualTo(7);
        assertThat(conversacion.getValue().getTitulo()).isEqualTo("¿Cómo van mis visualizaciones?");
    }

    @Test
    void continuarUnaConversacionEnviaElHistorialEnOrdenCronologico() {
        Conversacion propia = conversacion(5L, 7);
        when(conversaciones.findById(5L)).thenReturn(Optional.of(propia));
        when(mensajes.findTop10ByIdConversacionOrderByFechaDescIdDesc(5L)).thenReturn(List.of(
                mensaje(RolMensajeIa.ASISTENTE, "¡Hola!"), mensaje(RolMensajeIa.USUARIO, "hola")));

        servicio.enviar(7, new EnviarMensajeRequestDTO("¿y mis valoraciones?", 5L, null));

        ArgumentCaptor<SolicitudAsistenteIa> solicitud = ArgumentCaptor.forClass(SolicitudAsistenteIa.class);
        verify(servicioIa).responderAsistente(eq(7), eq(null), solicitud.capture());
        assertThat(solicitud.getValue().historial()).extracting(m -> m.contenido()).containsExactly("hola", "¡Hola!");
        assertThat(solicitud.getValue().pregunta()).isEqualTo("¿y mis valoraciones?");
    }

    @Test
    void elContextoSeArmaConElUsuarioDelTokenYElEmprendimientoPropioEnFoco() {
        when(emprendimientos.findById(3)).thenReturn(Optional.of(emprendimientoDe(7)));

        servicio.enviar(7, new EnviarMensajeRequestDTO("hola", null, 3));

        verify(contextoIaService).contextoDeUsuario(7, 3);
        verify(servicioIa).responderAsistente(eq(7), eq(3), any());
    }

    @Test
    void unEmprendimientoAjenoDa403YNoLlamaALaIa() {
        when(emprendimientos.findById(4)).thenReturn(Optional.of(emprendimientoDe(9)));

        assertThatThrownBy(() -> servicio.enviar(7, new EnviarMensajeRequestDTO("hola", null, 4)))
                .isInstanceOf(AccesoDenegadoException.class);
        verifyNoInteractions(servicioIa);
    }

    @Test
    void unaConversacionAjenaDa403YUnaInexistente404() {
        when(conversaciones.findById(8L)).thenReturn(Optional.of(conversacion(8L, 9)));
        when(conversaciones.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.enviar(7, new EnviarMensajeRequestDTO("hola", 8L, null)))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> servicio.mensajes(7, 8L)).isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> servicio.mensajes(7, 99L)).isInstanceOf(RecursoNoEncontradoException.class);
        verifyNoInteractions(servicioIa);
    }

    @Test
    void sinConsentimientoDa403YNoSeGuardaNada() {
        when(servicioIa.responderAsistente(eq(7), any(), any())).thenThrow(new ConsentimientoRequeridoException());

        assertThatThrownBy(() -> servicio.enviar(7, new EnviarMensajeRequestDTO("hola", null, null)))
                .isInstanceOf(ConsentimientoRequeridoException.class);
        verify(conversaciones, never()).save(any());
        verify(mensajes, never()).save(any());
    }

    @Test
    void unaRespuestaDegradadaSeGuardaMarcadaYTraeElMensajeDeContingencia() {
        when(servicioIa.responderAsistente(eq(7), any(), any())).thenReturn(new ResultadoIa<>("Café lleva 161 visualizaciones.",
                OrigenRespuestaIa.PLANTILLA, true, TipoFallaIa.TIEMPO_AGOTADO, "El asistente de IA tardó demasiado...",
                "plantilla", "plantilla-base-v1"));

        RespuestaChatDTO r = servicio.enviar(7, new EnviarMensajeRequestDTO("hola", null, null));

        assertThat(r.respuesta().degradado()).isTrue();
        assertThat(r.respuesta().origen()).isEqualTo("PLANTILLA");
        assertThat(r.mensajeContingencia()).startsWith("El asistente de IA tardó");
    }

    // ---------------------------------------------------------------- límite (RF-21), valores límite

    @ParameterizedTest
    @ValueSource(longs = {0, 1, 29})
    void pordebajoDelLimiteSePuedeEnviar(long yaUsados) {
        usados(yaUsados);

        servicio.enviar(7, new EnviarMensajeRequestDTO("hola", null, null));

        verify(servicioIa).responderAsistente(eq(7), any(), any());
    }

    @ParameterizedTest
    @ValueSource(longs = {30, 31})
    void alLlegarAlLimiteDa429SinLlamarALaIaNiGuardar(long yaUsados) {
        usados(yaUsados);
        ConsumoIa antiguo = new ConsumoIa();
        antiguo.setFecha(AHORA.minus(Duration.ofHours(20)));
        when(consumos.findFirstByIdUsuarioAndModuloAndFechaAfterOrderByFechaAsc(eq(7), eq(ModuloIa.ASISTENTE), any()))
                .thenReturn(Optional.of(antiguo));

        assertThatThrownBy(() -> servicio.enviar(7, new EnviarMensajeRequestDTO("hola", null, null)))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(429);
                    assertThat(e.getCodigo()).isEqualTo("LIMITE_ASISTENTE_ALCANZADO");
                    assertThat(e.getMessage()).contains("30 mensajes", "2026-12-01T19:00:00Z");
                });
        verifyNoInteractions(servicioIa);
        verify(mensajes, never()).save(any());
    }

    @Test
    void elUsoInformaRestantesYCuandoSeLiberaElProximo() {
        usados(4);
        ConsumoIa antiguo = new ConsumoIa();
        antiguo.setFecha(AHORA.minus(Duration.ofHours(2)));
        when(consumos.findFirstByIdUsuarioAndModuloAndFechaAfterOrderByFechaAsc(eq(7), eq(ModuloIa.ASISTENTE),
                eq(AHORA.minus(Duration.ofHours(24))))).thenReturn(Optional.of(antiguo));

        UsoDTO uso = servicio.uso(7);

        assertThat(uso).isEqualTo(new UsoDTO(30, 4, 26L, 24, AHORA.plus(Duration.ofHours(22))));
    }

    @Test
    void conLimiteCeroNoHayLimite() {
        servicio = servicio(0);
        usados(500);

        servicio.enviar(7, new EnviarMensajeRequestDTO("hola", null, null));

        assertThat(servicio.uso(7).restantes()).isNull();
    }

    // ---------------------------------------------------------------- historial y sugeridas

    @Test
    void elHistorialListaLasConversacionesPropiasYSusMensajes() {
        Conversacion propia = conversacion(5L, 7);
        when(conversaciones.findTop50ByIdUsuarioOrderByFechaActualizacionDescIdDesc(7)).thenReturn(List.of(propia));
        when(mensajes.countByIdConversacion(5L)).thenReturn(2L);
        when(conversaciones.findById(5L)).thenReturn(Optional.of(propia));
        when(mensajes.findByIdConversacionOrderByFechaAscIdAsc(5L)).thenReturn(List.of(
                mensaje(RolMensajeIa.USUARIO, "hola"), mensaje(RolMensajeIa.ASISTENTE, "¡Hola!")));

        assertThat(servicio.conversaciones(7)).singleElement().satisfies(c -> assertThat(c.totalMensajes()).isEqualTo(2));
        assertThat(servicio.mensajes(7, 5L).mensajes()).extracting(m -> m.rol()).containsExactly("USUARIO", "ASISTENTE");
    }

    @Test
    void lasPreguntasSugeridasIncluyenVisualizacionesYSiguientePaso() {
        assertThat(servicio.preguntasSugeridas()).extracting(p -> p.texto())
                .contains("¿Cómo van mis visualizaciones?", "¿Cuál es mi siguiente paso?");
    }

    @Test
    void elTituloSeRecortaA80Caracteres() {
        assertThat(Conversacion.tituloDe("x".repeat(200))).hasSize(80).endsWith("...");
        assertThat(Conversacion.tituloDe("  a \n b ")).isEqualTo("a b");
    }

    // ---------------------------------------------------------------- utilidades

    private AsistenteServiceImpl servicio(int limite) {
        return new AsistenteServiceImpl(conversaciones, mensajes, emprendimientos, consumos, contextoIaService, servicioIa,
                new AsistentePersistencia(conversaciones, mensajes), Clock.fixed(AHORA, ZoneOffset.UTC), limite,
                Duration.ofHours(24));
    }

    private void usados(long cantidad) {
        when(consumos.countByIdUsuarioAndModuloAndFechaAfter(eq(7), eq(ModuloIa.ASISTENTE), any())).thenReturn(cantidad);
    }

    private static Conversacion conversacion(Long id, int idUsuario) {
        Conversacion c = new Conversacion();
        c.setId(id);
        c.setIdUsuario(idUsuario);
        c.setTitulo("hola");
        c.setFechaCreacion(AHORA);
        c.setFechaActualizacion(AHORA);
        return c;
    }

    private MensajeAsistente mensaje(RolMensajeIa rol, String texto) {
        MensajeAsistente m = MensajeAsistente.de(5L, rol, texto, rol == RolMensajeIa.ASISTENTE ? OrigenRespuestaIa.IA : null,
                false, AHORA);
        m.setId(ids.incrementAndGet());
        return m;
    }

    private static Emprendimientos emprendimientoDe(int idDueno) {
        Usuarios dueno = new Usuarios();
        dueno.setId(idDueno);
        Emprendimientos e = new Emprendimientos();
        e.setId(3);
        e.setUsuarios(dueno);
        return e;
    }
}
