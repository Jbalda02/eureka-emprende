package com.example.eureka.formulario.application.service;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/** Límite de frecuencia de la valoración pública: por IP (generoso) y por emprendimiento (estricto) */
class LimiteValoracionesPublicasTest {

    private final RelojMovible reloj = new RelojMovible(Instant.parse("2026-11-29T15:00:00Z"));

    private LimiteValoracionesPublicas limite(int porIp, int porEmprendimiento) {
        return new LimiteValoracionesPublicas(reloj, porIp, Duration.ofMinutes(10), porEmprendimiento,
                Duration.ofMinutes(1), 10_000);
    }

    @Test
    void porEmprendimientoPermiteHastaElMaximoYRechazaElSiguiente() {
        LimiteValoracionesPublicas limite = limite(30, 10);
        for (int i = 0; i < 10; i++) {
            assertThat(limite.permitir("10.0.0." + i, 5)).isTrue();
        }
        assertThat(limite.permitir("10.0.0.99", 5)).isFalse();
        // Otro emprendimiento no se ve afectado
        assertThat(limite.permitir("10.0.0.99", 6)).isTrue();
    }

    @Test
    void laVentanaPorEmprendimientoEsCorta() {
        LimiteValoracionesPublicas limite = limite(30, 10);
        for (int i = 0; i < 10; i++) {
            limite.permitir("10.0.0." + i, 5);
        }
        reloj.avanzar(Duration.ofSeconds(59));
        assertThat(limite.permitir("10.0.0.50", 5)).isFalse();
        reloj.avanzar(Duration.ofSeconds(2));
        assertThat(limite.permitir("10.0.0.50", 5)).isTrue();
    }

    @Test
    void variosVisitantesDetrasDeLaMismaIpPuedenValorarVariosEmprendimientos() {
        LimiteValoracionesPublicas limite = limite(30, 10);
        // 30 valoraciones desde el wifi de una feria, repartidas en 6 emprendimientos
        for (int i = 0; i < 30; i++) {
            assertThat(limite.permitir("192.0.2.1", i % 6)).isTrue();
        }
        assertThat(limite.permitir("192.0.2.1", 7)).isFalse();
        reloj.avanzar(Duration.ofMinutes(10).plusSeconds(1));
        assertThat(limite.permitir("192.0.2.1", 7)).isTrue();
    }

    @Test
    void unMaximoCeroDesactivaEseLimite() {
        LimiteValoracionesPublicas limite = limite(0, 0);
        for (int i = 0; i < 100; i++) {
            assertThat(limite.permitir("192.0.2.1", 5)).isTrue();
        }
    }

    /** Reloj que la prueba avanza a mano */
    private static final class RelojMovible extends Clock {
        private Instant ahora;

        RelojMovible(Instant inicio) {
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
