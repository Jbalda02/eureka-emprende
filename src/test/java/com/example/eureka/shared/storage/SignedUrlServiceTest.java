package com.example.eureka.shared.storage;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class SignedUrlServiceTest {

    private static final Instant AHORA = Instant.parse("2026-10-27T12:00:00Z");

    private final SignedUrlService service =
            new SignedUrlService("secreto-de-prueba", Clock.fixed(AHORA, ZoneOffset.UTC));

    @Test
    void aceptaUnaFirmaVigente() {
        long expira = service.expiresAt(Duration.ofMinutes(10));
        String firma = service.sign("abc.pdf", expira);

        assertThat(service.isValid("abc.pdf", expira, firma)).isTrue();
    }

    @Test
    void rechazaUnaFirmaVencida() {
        long expira = AHORA.minusSeconds(1).getEpochSecond();
        String firma = service.sign("abc.pdf", expira);

        assertThat(service.isValid("abc.pdf", expira, firma)).isFalse();
    }

    @Test
    void aceptaElUltimoSegundoDeVigencia() {
        long expira = AHORA.getEpochSecond();

        assertThat(service.isValid("abc.pdf", expira, service.sign("abc.pdf", expira))).isTrue();
    }

    @Test
    void rechazaFirmasAlteradasOParaOtroArchivo() {
        long expira = service.expiresAt(Duration.ofMinutes(10));
        String firma = service.sign("abc.pdf", expira);

        assertThat(service.isValid("otro.pdf", expira, firma)).isFalse();
        assertThat(service.isValid("abc.pdf", expira + 60, firma)).isFalse();
        assertThat(service.isValid("abc.pdf", expira, firma + "x")).isFalse();
        assertThat(service.isValid("abc.pdf", expira, null)).isFalse();
    }

    @Test
    void rechazaFirmasDeOtroSecreto() {
        SignedUrlService otro = new SignedUrlService("otro-secreto", Clock.fixed(AHORA, ZoneOffset.UTC));
        long expira = service.expiresAt(Duration.ofMinutes(10));

        assertThat(service.isValid("abc.pdf", expira, otro.sign("abc.pdf", expira))).isFalse();
    }

    @Test
    void limitaLaVigenciaAQuinceMinutos() {
        long maximo = AHORA.plus(SignedUrlService.MAX_TTL).getEpochSecond();

        assertThat(service.expiresAt(Duration.ofMinutes(15))).isEqualTo(maximo);
        assertThat(service.expiresAt(Duration.ofHours(2))).isEqualTo(maximo);
        assertThat(service.expiresAt(Duration.ZERO)).isEqualTo(maximo);
        assertThat(service.expiresAt(null)).isEqualTo(maximo);
        assertThat(service.expiresAt(Duration.ofMinutes(14))).isEqualTo(maximo - 60);
    }
}
