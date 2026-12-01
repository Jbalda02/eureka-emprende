package com.example.eureka.autoevaluacion.domain.service;

import com.example.eureka.entrepreneurship.domain.model.OpcionRespuesta;
import com.example.eureka.formulario.domain.model.Pregunta;
import com.example.eureka.parametros.domain.model.UmbralAutoevaluacion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Promedio en estrellas de una valoración. Con los formularios completos de hoy (3 o 4 preguntas de
 * estrellas) los valores límite x1 = 1.1 y 4.9 del Caso 1 no se pueden producir por la API; aquí se
 * cubren con 10 respuestas, junto con su decisión de disparo.
 */
class PromedioValoracionTest {

    @ParameterizedTest(name = "valores={0} promedio={1} umbral={2} notifica={3}")
    @CsvSource({
            // x1 = min+ (1.1): nueve 1 y un 2
            "'1,1,1,1,1,1,1,1,1,2', 1.1, 3.0, true",
            "'1,1,1,1,1,1,1,1,1,2', 1.1, 1.1, false",
            "'1,1,1,1,1,1,1,1,1,2', 1.1, 1.0, false",
            // x1 = max- (4.9): nueve 5 y un 4
            "'5,5,5,5,5,5,5,5,5,4', 4.9, 3.0, false",
            "'5,5,5,5,5,5,5,5,5,4', 4.9, 4.9, false",
            "'5,5,5,5,5,5,5,5,5,4', 4.9, 5.0, true",
            // x1 = min y max
            "'1,1,1', 1.0, 1.1, true",
            "'5,5,5', 5.0, 5.0, false"
    })
    void valoresLimiteDelPromedio(String valores, String promedio, String umbral, boolean notifica) {
        List<OpcionRespuesta> respuestas = new ArrayList<>();
        String[] partes = valores.split(",");
        for (int i = 0; i < partes.length; i++) {
            respuestas.add(respuesta(i + 1, 5, Integer.parseInt(partes[i])));
        }

        BigDecimal calculado = PromedioValoracion.calcular(respuestas).orElseThrow();

        assertThat(calculado).isEqualByComparingTo(promedio);
        assertThat(UmbralAutoevaluacion.debeSolicitarAutoevaluacion(calculado, new BigDecimal(umbral))).isEqualTo(notifica);
    }

    @Test
    void laPreguntaDeEscalaDeDiezNoCuenta() {
        assertThat(PromedioValoracion.calcular(List.of(respuesta(1, 5, 2), respuesta(2, 10, 10))).orElseThrow())
                .isEqualByComparingTo("2");
    }

    @Test
    void sinPreguntasDeEstrellasNoHayPromedio() {
        assertThat(PromedioValoracion.calcular(List.of(respuesta(1, 10, 7)))).isEmpty();
        assertThat(PromedioValoracion.calcular(List.of())).isEmpty();
        assertThat(PromedioValoracion.calcular(null)).isEmpty();
    }

    @Test
    void conservaDecimalesSinRedondearAlPaso() {
        // 2, 2, 3 = 2.3333...: queda por debajo de 2.4 aunque redondeado a 0.1 sería 2.3
        assertThat(PromedioValoracion.calcular(List.of(respuesta(1, 5, 2), respuesta(2, 5, 2), respuesta(3, 5, 3)))
                .orElseThrow()).isEqualByComparingTo("2.3333");
    }

    private static OpcionRespuesta respuesta(long idPregunta, int escala, int valor) {
        Pregunta p = new Pregunta();
        p.setIdPregunta(idPregunta);
        p.setTipo("ESCALA");
        p.setNumeroRespuestas(escala);
        OpcionRespuesta r = new OpcionRespuesta();
        r.setPregunta(p);
        r.setValorescala(valor);
        return r;
    }
}
