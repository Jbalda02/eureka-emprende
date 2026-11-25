package com.example.eureka.auth.aplication.services;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ventana deslizante por correo y por IP (valores límite: la solicitud N se acepta y la N+1 no).
 */
class LimiteSolicitudesRecuperacionTest {

    private final RelojMovil reloj = new RelojMovil(Instant.parse("2026-11-24T15:00:00Z"));

    private LimiteSolicitudesRecuperacion limite(int porCorreo, int porIp) {
        return new LimiteSolicitudesRecuperacion(reloj, porCorreo, porIp, Duration.ofMinutes(15), 10_000);
    }

    @Test
    void aceptaHastaElMaximoPorCorreoYRechazaLaSiguiente() {
        LimiteSolicitudesRecuperacion limite = limite(3, 100);

        assertThat(limite.permitir("ana@uees.edu.ec", "1.1.1.1")).isTrue();
        assertThat(limite.permitir("ana@uees.edu.ec", "2.2.2.2")).isTrue();
        assertThat(limite.permitir("ana@uees.edu.ec", "3.3.3.3")).isTrue();
        assertThat(limite.permitir("ana@uees.edu.ec", "4.4.4.4")).isFalse();
    }

    @Test
    void elCorreoSeNormalizaParaQueNoSePuedaEsquivarElLimite() {
        LimiteSolicitudesRecuperacion limite = limite(1, 100);

        assertThat(limite.permitir("ana@uees.edu.ec", "1.1.1.1")).isTrue();
        assertThat(limite.permitir(" ANA@UEES.edu.ec ", "2.2.2.2")).isFalse();
    }

    @Test
    void aceptaHastaElMaximoPorIpYRechazaLaSiguiente() {
        LimiteSolicitudesRecuperacion limite = limite(100, 2);

        assertThat(limite.permitir("a@uees.edu.ec", "9.9.9.9")).isTrue();
        assertThat(limite.permitir("b@uees.edu.ec", "9.9.9.9")).isTrue();
        assertThat(limite.permitir("c@uees.edu.ec", "9.9.9.9")).isFalse();
        assertThat(limite.permitir("c@uees.edu.ec", "8.8.8.8")).isTrue();
    }

    @Test
    void laVentanaEsDeslizante() {
        LimiteSolicitudesRecuperacion limite = limite(2, 100);
        limite.permitir("ana@uees.edu.ec", "1.1.1.1");
        reloj.avanzar(Duration.ofMinutes(10));
        limite.permitir("ana@uees.edu.ec", "1.1.1.1");

        reloj.avanzar(Duration.ofMinutes(4));
        assertThat(limite.permitir("ana@uees.edu.ec", "1.1.1.1")).isFalse();

        // A los 15 minutos de la primera, esa ya no cuenta
        reloj.avanzar(Duration.ofMinutes(1));
        assertThat(limite.permitir("ana@uees.edu.ec", "1.1.1.1")).isTrue();
        assertThat(limite.permitir("ana@uees.edu.ec", "1.1.1.1")).isFalse();
    }

    @Test
    void lasSolicitudesRechazadasNoAlarganElBloqueo() {
        LimiteSolicitudesRecuperacion limite = limite(1, 100);
        limite.permitir("ana@uees.edu.ec", "1.1.1.1");
        for (int minuto = 1; minuto < 15; minuto++) {
            reloj.avanzar(Duration.ofMinutes(1));
            assertThat(limite.permitir("ana@uees.edu.ec", "1.1.1.1")).isFalse();
        }

        reloj.avanzar(Duration.ofMinutes(1));
        assertThat(limite.permitir("ana@uees.edu.ec", "1.1.1.1")).isTrue();
    }

    @Test
    void unMaximoDeCeroDesactivaEseLimite() {
        LimiteSolicitudesRecuperacion limite = limite(0, 0);

        for (int i = 0; i < 50; i++) {
            assertThat(limite.permitir("ana@uees.edu.ec", "1.1.1.1")).isTrue();
        }
    }

    @Test
    void conDemasiadasClavesDistintasRechazaLasNuevasPeroNoLasConocidas() {
        LimiteSolicitudesRecuperacion limite =
                new LimiteSolicitudesRecuperacion(reloj, 100, 100, Duration.ofMinutes(15), 2);
        assertThat(limite.permitir("a@uees.edu.ec", "1.1.1.1")).isTrue();
        assertThat(limite.permitir("b@uees.edu.ec", "1.1.1.1")).isTrue();

        assertThat(limite.permitir("c@uees.edu.ec", "1.1.1.1")).isFalse();
        assertThat(limite.permitir("a@uees.edu.ec", "1.1.1.1")).isTrue();

        // Pasada la ventana, la limpieza libera espacio
        reloj.avanzar(Duration.ofMinutes(16));
        assertThat(limite.permitir("c@uees.edu.ec", "1.1.1.1")).isTrue();
    }

    static final class RelojMovil extends Clock {
        private Instant ahora;

        RelojMovil(Instant inicio) {
            this.ahora = inicio;
        }

        void avanzar(Duration duracion) {
            ahora = ahora.plus(duracion);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }
}
