package com.example.eureka.consentimiento.application.service;

import com.example.eureka.auth.port.out.IUserRepository;
import com.example.eureka.consentimiento.domain.exception.ConsentimientoRequeridoException;
import com.example.eureka.consentimiento.domain.model.AlcanceConsentimiento;
import com.example.eureka.consentimiento.domain.model.ConsentimientoIa;
import com.example.eureka.consentimiento.domain.model.DocumentoConsentimientoIa;
import com.example.eureka.consentimiento.domain.model.EstadoConsentimiento;
import com.example.eureka.consentimiento.domain.model.ResultadoConsentimiento;
import com.example.eureka.consentimiento.infrastructure.dto.response.EstadoConsentimientoDTO;
import com.example.eureka.consentimiento.port.out.IConsentimientoIaRepository;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Consentimiento verificable para IA (RF-38, RNF-16): cada decisión se registra con usuario, versión,
 * alcance, resultado y fecha; sin uno vigente y completo, la transferencia se bloquea.
 */
@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
@MockitoSettings(strictness = Strictness.LENIENT)
class ConsentimientoIaServiceImplTest {

    private static final Instant AHORA = Instant.parse("2026-11-24T15:00:00Z");
    private static final String ALCANCE_COMPLETO = "ROADMAP,ASISTENTE";

    @Mock
    private IConsentimientoIaRepository repositorio;
    @Mock
    private IUserRepository usuarios;

    private ConsentimientoIaServiceImpl servicio;

    @BeforeEach
    void setUp() {
        servicio = new ConsentimientoIaServiceImpl(repositorio, usuarios, Clock.fixed(AHORA, ZoneOffset.UTC));
        when(repositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    // ---------------------------------------------------------------- estado

    @Test
    void sinRegistrosElEstadoEsSinRegistroYRequiereDecision() {
        ultimoEs(null);

        EstadoConsentimientoDTO estado = servicio.estado(7);

        assertThat(estado.vigente()).isFalse();
        assertThat(estado.estado()).isEqualTo(EstadoConsentimiento.SIN_REGISTRO);
        assertThat(estado.requiereDecision()).isTrue();
        assertThat(estado.versionActual()).isEqualTo(DocumentoConsentimientoIa.VERSION);
        assertThat(estado.alcance()).isEmpty();
    }

    @Test
    void unAceptadoDeUnaVersionAnteriorYaNoEsVigente() {
        ultimoEs(registro("0.9", ALCANCE_COMPLETO, ResultadoConsentimiento.ACEPTADO));

        EstadoConsentimientoDTO estado = servicio.estado(7);

        assertThat(estado.estado()).isEqualTo(EstadoConsentimiento.VERSION_ANTERIOR);
        assertThat(estado.vigente()).isFalse();
        assertThat(estado.requiereDecision()).isTrue();
        assertThat(estado.versionRegistrada()).isEqualTo("0.9");
    }

    // ---------------------------------------------------------------- registrar

    @Test
    void aceptarRegistraUsuarioVersionAlcanceResultadoYFecha(CapturedOutput salida) {
        EstadoConsentimientoDTO estado = servicio.registrar(7, " 1.2 ", true);

        ConsentimientoIa guardado = guardado();
        assertThat(guardado.getIdUsuario()).isEqualTo(7);
        assertThat(guardado.getVersion()).isEqualTo(DocumentoConsentimientoIa.VERSION);
        assertThat(guardado.getAlcance()).isEqualTo(ALCANCE_COMPLETO);
        assertThat(guardado.getResultado()).isEqualTo(ResultadoConsentimiento.ACEPTADO);
        assertThat(guardado.getFechaDecision()).isEqualTo(AHORA);
        assertThat(estado.vigente()).isTrue();
        assertThat(estado.estado()).isEqualTo(EstadoConsentimiento.ACEPTADO);
        assertThat(salida.getOut()).contains("modulo=consentimiento_ia operacion=aceptar resultado=registrado userId=7");
    }

    @Test
    void rechazarTambienQuedaRegistrado() {
        EstadoConsentimientoDTO estado = servicio.registrar(7, DocumentoConsentimientoIa.VERSION, false);

        assertThat(guardado().getResultado()).isEqualTo(ResultadoConsentimiento.RECHAZADO);
        assertThat(estado.estado()).isEqualTo(EstadoConsentimiento.RECHAZADO);
        assertThat(estado.vigente()).isFalse();
        assertThat(estado.requiereDecision()).isFalse();
    }

    @Test
    void responderAUnaVersionQueNoEsLaActualDevuelve409SinRegistrar() {
        assertThatThrownBy(() -> servicio.registrar(7, "0.9", true))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(409);
                    assertThat(e.getCodigo()).isEqualTo("CONSENTIMIENTO_VERSION_DESACTUALIZADA");
                });
        verify(repositorio, never()).save(any());
    }

    // ---------------------------------------------------------------- revocar

    @Test
    void revocarUnAceptadoAgregaUnRegistroRevocadoConLaMismaVersionYAlcance() {
        ultimoEs(registro(DocumentoConsentimientoIa.VERSION, ALCANCE_COMPLETO, ResultadoConsentimiento.ACEPTADO));

        EstadoConsentimientoDTO estado = servicio.revocar(7);

        ConsentimientoIa guardado = guardado();
        assertThat(guardado.getResultado()).isEqualTo(ResultadoConsentimiento.REVOCADO);
        assertThat(guardado.getVersion()).isEqualTo(DocumentoConsentimientoIa.VERSION);
        assertThat(guardado.getAlcance()).isEqualTo(ALCANCE_COMPLETO);
        assertThat(estado.estado()).isEqualTo(EstadoConsentimiento.REVOCADO);
        assertThat(estado.vigente()).isFalse();
    }

    @Test
    void revocarSinUnAceptadoNoAgregaRegistros() {
        ultimoEs(registro(DocumentoConsentimientoIa.VERSION, ALCANCE_COMPLETO, ResultadoConsentimiento.RECHAZADO));

        assertThat(servicio.revocar(7).estado()).isEqualTo(EstadoConsentimiento.RECHAZADO);
        verify(repositorio, never()).save(any());
    }

    // ---------------------------------------------------------------- bloqueo de la IA (RNF-16)

    @Test
    void conUnConsentimientoVigenteLaTransferenciaSePermite() {
        ultimoEs(registro(DocumentoConsentimientoIa.VERSION, ALCANCE_COMPLETO, ResultadoConsentimiento.ACEPTADO));

        assertThatCode(() -> servicio.exigirConsentimientoVigente(7, AlcanceConsentimiento.ROADMAP, "generar_roadmap"))
                .doesNotThrowAnyException();
    }

    @Test
    void sinRegistroLaTransferenciaSeBloqueaYQuedaEnElLog(CapturedOutput salida) {
        ultimoEs(null);

        assertThatThrownBy(() -> servicio.exigirConsentimientoVigente(7, AlcanceConsentimiento.ROADMAP, "generar_roadmap"))
                .isInstanceOfSatisfying(ConsentimientoRequeridoException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(403);
                    assertThat(e.getCodigo()).isEqualTo("CONSENTIMIENTO_REQUERIDO");
                });
        assertThat(salida.getOut())
                .contains("modulo=ia operacion=generar_roadmap resultado=bloqueado_sin_consentimiento userId=7");
    }

    @Test
    void rechazadoRevocadoOVersionAnteriorBloquean() {
        for (ConsentimientoIa ultimo : List.of(
                registro(DocumentoConsentimientoIa.VERSION, ALCANCE_COMPLETO, ResultadoConsentimiento.RECHAZADO),
                registro(DocumentoConsentimientoIa.VERSION, ALCANCE_COMPLETO, ResultadoConsentimiento.REVOCADO),
                registro("0.9", ALCANCE_COMPLETO, ResultadoConsentimiento.ACEPTADO))) {
            ultimoEs(ultimo);
            assertThatThrownBy(() -> servicio.exigirConsentimientoVigente(7, AlcanceConsentimiento.ROADMAP, "generar_roadmap"))
                    .as(ultimo.getResultado() + " " + ultimo.getVersion())
                    .isInstanceOf(ConsentimientoRequeridoException.class);
        }
    }

    @Test
    void unAlcanceQueNoIncluyeLaFuncionBloquea() {
        ultimoEs(registro(DocumentoConsentimientoIa.VERSION, "ASISTENTE", ResultadoConsentimiento.ACEPTADO));

        assertThatThrownBy(() -> servicio.exigirConsentimientoVigente(7, AlcanceConsentimiento.ROADMAP, "generar_roadmap"))
                .isInstanceOf(ConsentimientoRequeridoException.class);
    }

    /** RNF-16: si falta cualquiera de los datos del registro, la transferencia se bloquea */
    @Test
    void unRegistroIncompletoBloquea() {
        for (ConsentimientoIa incompleto : List.of(
                ConsentimientoIa.registrar(7, DocumentoConsentimientoIa.VERSION, "", ResultadoConsentimiento.ACEPTADO, AHORA),
                ConsentimientoIa.registrar(7, DocumentoConsentimientoIa.VERSION, "DESCONOCIDO", ResultadoConsentimiento.ACEPTADO, AHORA),
                ConsentimientoIa.registrar(7, DocumentoConsentimientoIa.VERSION, ALCANCE_COMPLETO, ResultadoConsentimiento.ACEPTADO, null),
                ConsentimientoIa.registrar(null, DocumentoConsentimientoIa.VERSION, ALCANCE_COMPLETO, ResultadoConsentimiento.ACEPTADO, AHORA))) {
            ultimoEs(incompleto);
            assertThatThrownBy(() -> servicio.exigirConsentimientoVigente(7, AlcanceConsentimiento.ROADMAP, "generar_roadmap"))
                    .isInstanceOf(ConsentimientoRequeridoException.class);
        }
    }

    @Test
    void sinTitularLaTransferenciaSeBloquea() {
        assertThatThrownBy(() -> servicio.exigirConsentimientoVigente(null, AlcanceConsentimiento.ROADMAP, "generar_roadmap"))
                .isInstanceOf(ConsentimientoRequeridoException.class);
    }

    // ---------------------------------------------------------------- historial

    @Test
    void elHistorialDeUnUsuarioInexistenteDevuelve404() {
        when(usuarios.existsById(99)).thenReturn(false);

        assertThatThrownBy(() -> servicio.historialDeUsuario(99)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void elHistorialListaLasDecisionesDeMasRecienteAMasAntigua() {
        when(usuarios.existsById(7)).thenReturn(true);
        when(repositorio.findByIdUsuarioOrderByFechaDecisionDescIdDesc(7)).thenReturn(List.of(
                registro(DocumentoConsentimientoIa.VERSION, ALCANCE_COMPLETO, ResultadoConsentimiento.REVOCADO),
                registro(DocumentoConsentimientoIa.VERSION, ALCANCE_COMPLETO, ResultadoConsentimiento.ACEPTADO)));

        assertThat(servicio.historialDeUsuario(7))
                .extracting(r -> r.resultado())
                .containsExactly(ResultadoConsentimiento.REVOCADO, ResultadoConsentimiento.ACEPTADO);
    }

    // ---------------------------------------------------------------- utilidades

    private void ultimoEs(ConsentimientoIa registro) {
        when(repositorio.findFirstByIdUsuarioOrderByFechaDecisionDescIdDesc(7)).thenReturn(Optional.ofNullable(registro));
    }

    private static ConsentimientoIa registro(String version, String alcance, ResultadoConsentimiento resultado) {
        return ConsentimientoIa.registrar(7, version, alcance, resultado, AHORA.minusSeconds(3600));
    }

    private ConsentimientoIa guardado() {
        ArgumentCaptor<ConsentimientoIa> captor = ArgumentCaptor.forClass(ConsentimientoIa.class);
        verify(repositorio).save(captor.capture());
        return captor.getValue();
    }
}
