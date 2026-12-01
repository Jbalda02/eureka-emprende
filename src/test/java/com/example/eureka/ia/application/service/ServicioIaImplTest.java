package com.example.eureka.ia.application.service;

import com.example.eureka.consentimiento.domain.exception.ConsentimientoRequeridoException;
import com.example.eureka.consentimiento.domain.model.AlcanceConsentimiento;
import com.example.eureka.consentimiento.port.in.ConsentimientoIaService;
import com.example.eureka.ia.domain.model.ConsumoIa;
import com.example.eureka.ia.domain.model.ModuloIa;
import com.example.eureka.ia.domain.model.OrigenRespuestaIa;
import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.ProveedorIaException;
import com.example.eureka.ia.domain.model.RespuestaProveedorIa;
import com.example.eureka.ia.domain.model.ResultadoIa;
import com.example.eureka.ia.domain.model.SolicitudAsistenteIa;
import com.example.eureka.ia.domain.model.SolicitudRoadmapIa;
import com.example.eureka.ia.domain.model.TipoFallaIa;
import com.example.eureka.ia.infrastructure.adapter.PlantillaProveedorIa;
import com.example.eureka.ia.port.out.IConsumoIaRepository;
import com.example.eureka.ia.port.out.ProveedorIa;
import com.example.eureka.roadmap.domain.model.HitoRoadmap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static com.example.eureka.ia.soporte.ContextosDePrueba.basico;
import static com.example.eureka.ia.soporte.ContextosDePrueba.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Orquestación de la IA: consentimiento antes de todo (RF-38), proveedor con tiempo límite y plantilla de
 * respaldo (RF-15, RNF-04), log (RNF-15) y consumo (RF-33, RNF-05). Sin llamadas reales: el proveedor es un mock.
 */
@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
@MockitoSettings(strictness = Strictness.LENIENT)
class ServicioIaImplTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T15:00:00Z");

    @Mock
    private ProveedorIa proveedor;
    @Mock
    private ConsentimientoIaService consentimiento;
    @Mock
    private IConsumoIaRepository consumos;

    private ExecutorService ejecutor;
    private ServicioIaImpl servicio;

    @BeforeEach
    void setUp() {
        ejecutor = Executors.newVirtualThreadPerTaskExecutor();
        when(proveedor.nombre()).thenReturn("anthropic");
        when(proveedor.modelo()).thenReturn("claude-opus-5-5");
        when(proveedor.esExterno()).thenReturn(true);
        servicio = new ServicioIaImpl(proveedor, new PlantillaProveedorIa(), consentimiento, consumos, ejecutor,
                Clock.fixed(AHORA, ZoneOffset.UTC), 1);
    }

    @AfterEach
    void tearDown() {
        ejecutor.shutdownNow();
    }

    // ---------------------------------------------------------------- roadmap

    @Test
    void conConsentimientoElRoadmapSaleDelProveedorYSeRegistraElConsumo(CapturedOutput salida) {
        PlanRoadmapIa plan = new PlanRoadmapIa(List.of(new PlanRoadmapIa.Fase("Validación", "o",
                List.of(new PlanRoadmapIa.Tarea("Conseguir 5 valoraciones", "d", "VALORACIONES_5")))));
        when(proveedor.generarRoadmap(any())).thenReturn(new RespuestaProveedorIa<>(plan, "claude-opus-5-5", 1200L, 800L));

        ResultadoIa<PlanRoadmapIa> r = servicio.generarRoadmap(7, solicitudRoadmap());

        assertThat(r.origen()).isEqualTo(OrigenRespuestaIa.IA);
        assertThat(r.degradado()).isFalse();
        assertThat(r.mensajeContingencia()).isNull();
        assertThat(r.contenido().fases()).hasSize(1);
        verify(consentimiento).exigirConsentimientoVigente(7, AlcanceConsentimiento.ROADMAP, "generar_roadmap");
        ConsumoIa consumo = consumoGuardado();
        assertThat(consumo.getIdUsuario()).isEqualTo(7);
        assertThat(consumo.getIdEmprendimiento()).isEqualTo(3);
        assertThat(consumo.getModulo()).isEqualTo(ModuloIa.ROADMAP);
        assertThat(consumo.getResultado()).isEqualTo("exito");
        assertThat(consumo.getTokensEntrada()).isEqualTo(1200);
        assertThat(consumo.getTokensSalida()).isEqualTo(800);
        assertThat(consumo.getFuentes()).contains("metricas_generales", "valoraciones");
        assertThat(consumo.getFecha()).isEqualTo(AHORA);
        assertThat(salida.getOut())
                .contains("modulo=ia operacion=generar_roadmap resultado=exito userId=7")
                .contains("proveedor=anthropic modelo=claude-opus-5-5", "tokensEntrada=1200", "emprendimientoId=3")
                // Nunca el prompt
                .doesNotContain("Nació en la universidad");
    }

    @Test
    void sinConsentimientoNoSeContactaAlProveedorNiSeRegistraConsumo() {
        doThrow(new ConsentimientoRequeridoException()).when(consentimiento)
                .exigirConsentimientoVigente(7, AlcanceConsentimiento.ROADMAP, "generar_roadmap");

        assertThatThrownBy(() -> servicio.generarRoadmap(7, solicitudRoadmap()))
                .isInstanceOf(ConsentimientoRequeridoException.class);
        verify(proveedor, never()).generarRoadmap(any());
        verifyNoInteractions(consumos);
    }

    @Test
    void unaFallaDelProveedorDegradaALaPlantillaConMensajeDeContingencia(CapturedOutput salida) {
        when(proveedor.generarRoadmap(any())).thenThrow(
                new ProveedorIaException(TipoFallaIa.CUOTA_AGOTADA, true, "HTTP 429"));

        ResultadoIa<PlanRoadmapIa> r = servicio.generarRoadmap(7, solicitudRoadmap());

        assertThat(r.degradado()).isTrue();
        assertThat(r.origen()).isEqualTo(OrigenRespuestaIa.PLANTILLA);
        assertThat(r.motivo()).isEqualTo(TipoFallaIa.CUOTA_AGOTADA);
        assertThat(r.mensajeContingencia()).startsWith("El servicio de IA alcanzó su límite");
        assertThat(r.contenido().fases()).hasSize(5);
        assertThat(consumoGuardado().getResultado()).isEqualTo("degradado");
        assertThat(consumoGuardado().getMotivoDegradacion()).isEqualTo("CUOTA_AGOTADA");
        assertThat(salida.getOut()).contains("resultado=degradado", "motivo=CUOTA_AGOTADA", "reintentable=true");
    }

    @Test
    void siElProveedorSuperaElTiempoLimiteSeRespondeConLaPlantillaAntesDe12Segundos() {
        when(proveedor.generarRoadmap(any())).thenAnswer(inv -> {
            Thread.sleep(30_000);
            return null;
        });

        long inicio = System.nanoTime();
        ResultadoIa<PlanRoadmapIa> r = servicio.generarRoadmap(7, solicitudRoadmap());
        long ms = (System.nanoTime() - inicio) / 1_000_000;

        assertThat(r.degradado()).isTrue();
        assertThat(r.motivo()).isEqualTo(TipoFallaIa.TIEMPO_AGOTADO);
        assertThat(r.mensajeContingencia()).startsWith("El asistente de IA tardó demasiado");
        assertThat(ms).isLessThan(12_000);
    }

    @Test
    void unaRespuestaSinFasesUtilesSeDegradaComoRespuestaInvalida() {
        when(proveedor.generarRoadmap(any())).thenReturn(
                RespuestaProveedorIa.sinConsumo(new PlanRoadmapIa(List.of()), "claude-opus-5-5"));

        ResultadoIa<PlanRoadmapIa> r = servicio.generarRoadmap(7, solicitudRoadmap());

        assertThat(r.degradado()).isTrue();
        assertThat(r.motivo()).isEqualTo(TipoFallaIa.RESPUESTA_INVALIDA);
    }

    @Test
    void unaExcepcionInesperadaTambienSeDegrada() {
        when(proveedor.generarRoadmap(any())).thenThrow(new IllegalStateException("x"));

        ResultadoIa<PlanRoadmapIa> r = servicio.generarRoadmap(7, solicitudRoadmap());

        assertThat(r.degradado()).isTrue();
        assertThat(r.motivo()).isEqualTo(TipoFallaIa.ERROR_INESPERADO);
    }

    @Test
    void conElProveedorPlantillaNoHayDegradacionPeroSiConsentimientoYConsumo() {
        servicio = new ServicioIaImpl(new PlantillaProveedorIa(), new PlantillaProveedorIa(), consentimiento, consumos,
                ejecutor, Clock.fixed(AHORA, ZoneOffset.UTC), 1);

        ResultadoIa<PlanRoadmapIa> r = servicio.generarRoadmap(7, solicitudRoadmap());

        assertThat(r.origen()).isEqualTo(OrigenRespuestaIa.PLANTILLA);
        assertThat(r.degradado()).isFalse();
        assertThat(r.proveedor()).isEqualTo("plantilla");
        verify(consentimiento).exigirConsentimientoVigente(7, AlcanceConsentimiento.ROADMAP, "generar_roadmap");
        assertThat(consumoGuardado().getResultado()).isEqualTo("plantilla");
    }

    @Test
    void unaFallaAlRegistrarElConsumoNoTumbaLaOperacion() {
        when(proveedor.generarRoadmap(any())).thenThrow(new ProveedorIaException(TipoFallaIa.CONEXION, true, "red"));
        when(consumos.save(any())).thenThrow(new IllegalStateException("base caída"));

        assertThat(servicio.generarRoadmap(7, solicitudRoadmap()).degradado()).isTrue();
    }

    // ---------------------------------------------------------------- asistente

    @Test
    void elAsistenteRespondeConElProveedorYExigeElAlcanceAsistente() {
        when(proveedor.responderAsistente(any())).thenReturn(new RespuestaProveedorIa<>("  Llevas 161 visitas.  ",
                "claude-opus-5-5", 500L, 60L));

        ResultadoIa<String> r = servicio.responderAsistente(7, null, solicitudChat("¿visitas?"));

        assertThat(r.contenido()).isEqualTo("Llevas 161 visitas.");
        assertThat(r.origen()).isEqualTo(OrigenRespuestaIa.IA);
        verify(consentimiento).exigirConsentimientoVigente(7, AlcanceConsentimiento.ASISTENTE, "responder_asistente");
        assertThat(consumoGuardado().getModulo()).isEqualTo(ModuloIa.ASISTENTE);
    }

    @Test
    void sinConsentimientoElAsistenteDa403SinLlamarAlProveedor() {
        doThrow(new ConsentimientoRequeridoException()).when(consentimiento)
                .exigirConsentimientoVigente(7, AlcanceConsentimiento.ASISTENTE, "responder_asistente");

        assertThatThrownBy(() -> servicio.responderAsistente(7, null, solicitudChat("hola")))
                .isInstanceOf(ConsentimientoRequeridoException.class);
        verify(proveedor, never()).responderAsistente(any());
    }

    @Test
    void siElProveedorDelAsistenteFallaSeRespondeConDatosReales() {
        when(proveedor.responderAsistente(any())).thenThrow(new ProveedorIaException(TipoFallaIa.NO_DISPONIBLE, true, "HTTP 529"));

        ResultadoIa<String> r = servicio.responderAsistente(7, 3, solicitudChat("¿Cómo van mis visualizaciones?"));

        assertThat(r.degradado()).isTrue();
        assertThat(r.contenido()).contains("161 visualizaciones");
        assertThat(r.mensajeContingencia()).contains("respuesta básica");
    }

    @Test
    void unaRespuestaVaciaDelAsistenteSeDegrada() {
        when(proveedor.responderAsistente(any())).thenReturn(RespuestaProveedorIa.sinConsumo(" ", "m"));

        assertThat(servicio.responderAsistente(7, null, solicitudChat("hola")).motivo())
                .isEqualTo(TipoFallaIa.RESPUESTA_INVALIDA);
    }

    private ConsumoIa consumoGuardado() {
        ArgumentCaptor<ConsumoIa> captor = ArgumentCaptor.forClass(ConsumoIa.class);
        verify(consumos).save(captor.capture());
        return captor.getValue();
    }

    private static SolicitudRoadmapIa solicitudRoadmap() {
        return new SolicitudRoadmapIa(basico(), HitoRoadmap.paraIa());
    }

    private static SolicitudAsistenteIa solicitudChat(String pregunta) {
        return new SolicitudAsistenteIa(usuario(basico()), List.of(), pregunta);
    }
}
