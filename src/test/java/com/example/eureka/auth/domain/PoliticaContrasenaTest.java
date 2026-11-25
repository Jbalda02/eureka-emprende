package com.example.eureka.auth.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Valores límite de la longitud: 7 caracteres (rechazo), 8 (mínimo aceptado), 72 bytes (máximo de
 * BCrypt aceptado) y 73 bytes (rechazo).
 */
class PoliticaContrasenaTest {

    @ParameterizedTest
    @ValueSource(strings = {"abcdefg1", "Clave2026", "contraseña1", "1234567a", "con espacio 9"})
    void aceptaContrasenasConOchoCaracteresLetraYNumero(String contrasena) {
        assertThat(PoliticaContrasena.incumplimiento(contrasena)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abcdef1", "abcdefgh", "12345678", "!!!!!!!!", "        "})
    void rechazaContrasenasDebiles(String contrasena) {
        assertThat(PoliticaContrasena.incumplimiento(contrasena)).contains(PoliticaContrasena.MENSAJE_DEBIL);
    }

    @Test
    void aceptaHasta72BytesYRechazaDesde73() {
        String maxima = "a1" + "x".repeat(70);
        String excedida = maxima + "x";

        assertThat(PoliticaContrasena.incumplimiento(maxima)).isEmpty();
        assertThat(PoliticaContrasena.incumplimiento(excedida)).contains(PoliticaContrasena.MENSAJE_DEMASIADO_LARGA);
    }

    /** El máximo son 72 bytes en UTF-8, no 72 caracteres: la ñ ocupa 2 bytes y un emoji 4 */
    @Test
    void elMaximoSeMideEnBytesNoEnCaracteres() {
        String conEnesAlLimite = "a1" + "ñ".repeat(35);   // 37 caracteres, 72 bytes
        String conEnesExcedida = "a1" + "ñ".repeat(36);   // 38 caracteres, 74 bytes
        String conEmojis = "a1" + "😀".repeat(18); // 20 caracteres, 74 bytes

        assertThat(conEnesExcedida.codePointCount(0, conEnesExcedida.length())).isLessThan(72);
        assertThat(PoliticaContrasena.incumplimiento(conEnesAlLimite)).isEmpty();
        assertThat(PoliticaContrasena.incumplimiento(conEnesExcedida)).contains(PoliticaContrasena.MENSAJE_DEMASIADO_LARGA);
        assertThat(PoliticaContrasena.incumplimiento(conEmojis)).contains(PoliticaContrasena.MENSAJE_DEMASIADO_LARGA);
    }

    @Test
    void elMinimoSeMideEnCaracteres() {
        // "ñandú1á" ocupa 10 bytes pero tiene 7 caracteres: no llega al mínimo
        assertThat(PoliticaContrasena.incumplimiento("ñandú12á")).isEmpty();
        assertThat(PoliticaContrasena.incumplimiento("ñandú1á")).contains(PoliticaContrasena.MENSAJE_DEBIL);
    }
}
