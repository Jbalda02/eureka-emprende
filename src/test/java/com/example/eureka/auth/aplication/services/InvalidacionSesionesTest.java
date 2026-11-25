package com.example.eureka.auth.aplication.services;

import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacionTest.RelojMovil;
import com.example.eureka.auth.port.out.ITokenRestablecimientoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Un JWT emitido antes del último restablecimiento de contraseña queda invalidado. El iat tiene
 * precisión de segundos: se compara contra fecha_uso truncada al segundo.
 */
class InvalidacionSesionesTest {

    private static final Integer USUARIO = 7;
    /** fecha_uso con microsegundos, como la guarda PostgreSQL */
    private static final Instant RESTABLECIDA = Instant.parse("2026-11-24T15:00:10.654321Z");

    private final RelojMovil reloj = new RelojMovil(Instant.parse("2026-11-24T15:05:00Z"));
    private ITokenRestablecimientoRepository repositorio;
    private InvalidacionSesiones invalidacion;

    @BeforeEach
    void setUp() {
        repositorio = mock(ITokenRestablecimientoRepository.class);
        invalidacion = new InvalidacionSesiones(repositorio, reloj, Duration.ofSeconds(30));
    }

    @AfterEach
    void limpiar() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void sinRestablecimientosNingunTokenEstaInvalidado() {
        assertThat(invalidacion.tokenInvalidado(USUARIO, Instant.parse("2020-01-01T00:00:00Z"))).isFalse();
    }

    @Test
    void unTokenEmitidoAntesDelRestablecimientoQuedaInvalidado() {
        when(repositorio.ultimoRestablecimiento(USUARIO)).thenReturn(RESTABLECIDA);

        assertThat(invalidacion.tokenInvalidado(USUARIO, Instant.parse("2026-11-24T14:00:00Z"))).isTrue();
        assertThat(invalidacion.tokenInvalidado(USUARIO, Instant.parse("2026-11-24T15:00:09Z"))).isTrue();
    }

    @Test
    void elLoginJustoDespuesDelRestablecimientoEnElMismoSegundoEsValido() {
        when(repositorio.ultimoRestablecimiento(USUARIO)).thenReturn(RESTABLECIDA);

        // Login a las 15:00:10.900: su iat es 15:00:10 (sin milisegundos), anterior a 15:00:10.654
        assertThat(invalidacion.tokenInvalidado(USUARIO, Instant.parse("2026-11-24T15:00:10Z"))).isFalse();
        assertThat(invalidacion.tokenInvalidado(USUARIO, Instant.parse("2026-11-24T15:00:11Z"))).isFalse();
    }

    @Test
    void unTokenSinIatSeRechazaSiHuboRestablecimiento() {
        when(repositorio.ultimoRestablecimiento(USUARIO)).thenReturn(RESTABLECIDA);

        assertThat(invalidacion.tokenInvalidado(USUARIO, null)).isTrue();
    }

    @Test
    void sinIdDeUsuarioNoConsultaNada() {
        assertThat(invalidacion.tokenInvalidado(null, Instant.now())).isFalse();
        verify(repositorio, times(0)).ultimoRestablecimiento(null);
    }

    @Test
    void consultaLaBaseUnaVezPorUsuarioMientrasDuraElCache() {
        Instant iat = Instant.parse("2026-11-24T15:04:00Z");
        for (int i = 0; i < 5; i++) {
            invalidacion.tokenInvalidado(USUARIO, iat);
        }
        verify(repositorio, times(1)).ultimoRestablecimiento(USUARIO);

        reloj.avanzar(Duration.ofSeconds(31));
        invalidacion.tokenInvalidado(USUARIO, iat);
        verify(repositorio, times(2)).ultimoRestablecimiento(USUARIO);
    }

    @Test
    void alRestablecerSinTransaccionElCambioSeVeEnLaSiguientePeticion() {
        Instant iat = Instant.parse("2026-11-24T15:04:00Z");
        assertThat(invalidacion.tokenInvalidado(USUARIO, iat)).isFalse();

        when(repositorio.ultimoRestablecimiento(USUARIO)).thenReturn(Instant.parse("2026-11-24T15:04:30Z"));
        invalidacion.alRestablecerContrasena(USUARIO);

        // Sin esperar al TTL del caché
        assertThat(invalidacion.tokenInvalidado(USUARIO, iat)).isTrue();
    }

    @Test
    void dentroDeUnaTransaccionElCacheSeBorraRecienAlConfirmar() {
        Instant iat = Instant.parse("2026-11-24T15:04:00Z");
        invalidacion.tokenInvalidado(USUARIO, iat);
        when(repositorio.ultimoRestablecimiento(USUARIO)).thenReturn(Instant.parse("2026-11-24T15:04:30Z"));

        TransactionSynchronizationManager.initSynchronization();
        invalidacion.alRestablecerContrasena(USUARIO);
        // Antes del commit sigue el valor anterior (otra petición no debe guardar en caché un dato sin confirmar)
        assertThat(invalidacion.tokenInvalidado(USUARIO, iat)).isFalse();

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertThat(invalidacion.tokenInvalidado(USUARIO, iat)).isTrue();
    }
}
