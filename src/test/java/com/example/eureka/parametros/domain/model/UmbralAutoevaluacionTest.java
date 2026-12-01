package com.example.eureka.parametros.domain.model;

import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.DatosInvalidosException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Análisis de valores límite, Caso 1 (Entregable-04): x1 = promedio, x2 = umbral, dominio [1.0, 5.0] y
 * paso 0.1. Se notifica si y solo si promedio &lt; umbral; fuera de rango, 400.
 */
class UmbralAutoevaluacionTest {

    /** Tabla 6: variante normal (4n + 1 = 9) */
    @ParameterizedTest(name = "normal {index}: promedio={0} umbral={1} notifica={2}")
    @CsvSource({
            "3.0, 3.0, false",
            "1.0, 3.0, true",
            "1.1, 3.0, true",
            "4.9, 3.0, false",
            "5.0, 3.0, false",
            "3.0, 1.0, false",
            "3.0, 1.1, false",
            "3.0, 4.9, true",
            "3.0, 5.0, true"
    })
    void varianteNormal(String promedio, String umbral, boolean notifica) {
        assertThat(UmbralAutoevaluacion.debeSolicitarAutoevaluacion(new BigDecimal(promedio), new BigDecimal(umbral)))
                .isEqualTo(notifica);
    }

    /** Tabla 7: variante robusta (6n + 1 = 13); "400" = rechazo por estar fuera de rango */
    @ParameterizedTest(name = "robusta {index}: promedio={0} umbral={1} salida={2}")
    @CsvSource({
            "3.0, 3.0, NO",
            "0.9, 3.0, 400",
            "1.0, 3.0, SI",
            "1.1, 3.0, SI",
            "4.9, 3.0, NO",
            "5.0, 3.0, NO",
            "5.1, 3.0, 400",
            "3.0, 0.9, 400",
            "3.0, 1.0, NO",
            "3.0, 1.1, NO",
            "3.0, 4.9, SI",
            "3.0, 5.0, SI",
            "3.0, 5.1, 400"
    })
    void varianteRobusta(String promedio, String umbral, String salida) {
        BigDecimal x1 = new BigDecimal(promedio);
        BigDecimal x2 = new BigDecimal(umbral);
        if ("400".equals(salida)) {
            assertThatThrownBy(() -> UmbralAutoevaluacion.debeSolicitarAutoevaluacion(x1, x2))
                    .isInstanceOfSatisfying(BusinessException.class, e -> {
                        assertThat(e.getStatus().value()).isEqualTo(400);
                        assertThat(e.getCodigo()).isEqualTo(CodigoError.DATOS_INVALIDOS);
                    });
        } else {
            assertThat(UmbralAutoevaluacion.debeSolicitarAutoevaluacion(x1, x2)).isEqualTo("SI".equals(salida));
        }
    }

    /** Tabla 8: peor caso (5^n = 25) */
    @ParameterizedTest(name = "peor caso {index}: promedio={0} umbral={1} notifica={2}")
    @CsvSource({
            "1.0, 1.0, false", "1.0, 1.1, true", "1.0, 3.0, true", "1.0, 4.9, true", "1.0, 5.0, true",
            "1.1, 1.0, false", "1.1, 1.1, false", "1.1, 3.0, true", "1.1, 4.9, true", "1.1, 5.0, true",
            "3.0, 1.0, false", "3.0, 1.1, false", "3.0, 3.0, false", "3.0, 4.9, true", "3.0, 5.0, true",
            "4.9, 1.0, false", "4.9, 1.1, false", "4.9, 3.0, false", "4.9, 4.9, false", "4.9, 5.0, true",
            "5.0, 1.0, false", "5.0, 1.1, false", "5.0, 3.0, false", "5.0, 4.9, false", "5.0, 5.0, false"
    })
    void peorCaso(String promedio, String umbral, boolean notifica) {
        assertThat(UmbralAutoevaluacion.debeSolicitarAutoevaluacion(new BigDecimal(promedio), new BigDecimal(umbral)))
                .isEqualTo(notifica);
    }

    @Test
    void unPromedioNuloSeRechaza() {
        assertThatThrownBy(() -> UmbralAutoevaluacion.debeSolicitarAutoevaluacion(null, new BigDecimal("2.0")))
                .isInstanceOf(DatosInvalidosException.class);
    }

    /** Valores del PUT del administrador en los límites del dominio */
    @ParameterizedTest
    @ValueSource(strings = {"1.0", "1.1", "3.0", "4.9", "5.0", "2", "2.50"})
    void umbralesValidos(String valor) {
        assertThat(UmbralAutoevaluacion.validar(new BigDecimal(valor)))
                .isEqualByComparingTo(valor)
                .satisfies(v -> assertThat(v.scale()).isEqualTo(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.9", "5.1", "0", "-1", "2.55", "1.05", "4.99"})
    void umbralesInvalidos(String valor) {
        assertThatThrownBy(() -> UmbralAutoevaluacion.validar(new BigDecimal(valor)))
                .isInstanceOfSatisfying(DatosInvalidosException.class,
                        e -> assertThat(e.getErrores()).extracting(er -> er.campo()).containsExactly("umbral"));
    }

    @Test
    void unUmbralNuloSeRechaza() {
        assertThatThrownBy(() -> UmbralAutoevaluacion.validar(null)).isInstanceOf(DatosInvalidosException.class);
    }
}
