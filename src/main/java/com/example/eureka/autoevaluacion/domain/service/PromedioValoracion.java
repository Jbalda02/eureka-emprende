package com.example.eureka.autoevaluacion.domain.service;

import com.example.eureka.entrepreneurship.domain.model.OpcionRespuesta;
import com.example.eureka.formulario.domain.model.Pregunta;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Promedio en estrellas de una valoración (RF-10): media de las respuestas a las preguntas de escala de 5.
 * La pregunta de recomendación (escala de 10) no entra: no es una calificación en estrellas y sacaba el
 * promedio del rango [1, 5]. Lo usan el disparo de la autoevaluación, los listados y el resultado (RF-08).
 */
public final class PromedioValoracion {

    public static final String TIPO_ESCALA = "ESCALA";
    public static final int ESCALA_ESTRELLAS = 5;
    /** Decimales del promedio que se compara con el umbral (más que el paso de 0.1, para no redondear) */
    private static final int ESCALA_CALCULO = 4;

    private PromedioValoracion() {
    }

    public static boolean esPreguntaDeEstrellas(Pregunta pregunta) {
        return pregunta != null && TIPO_ESCALA.equalsIgnoreCase(pregunta.getTipo())
                && pregunta.getNumeroRespuestas() != null && pregunta.getNumeroRespuestas() == ESCALA_ESTRELLAS;
    }

    /** @return el promedio, o vacío si la valoración no tiene respuestas de estrellas */
    public static Optional<BigDecimal> calcular(Collection<OpcionRespuesta> respuestas) {
        List<Integer> valores = respuestas == null ? List.of() : respuestas.stream()
                .filter(r -> r != null && r.getValorescala() != null && esPreguntaDeEstrellas(r.getPregunta()))
                .map(OpcionRespuesta::getValorescala)
                .toList();
        if (valores.isEmpty()) {
            return Optional.empty();
        }
        long suma = valores.stream().mapToLong(Integer::longValue).sum();
        return Optional.of(BigDecimal.valueOf(suma)
                .divide(BigDecimal.valueOf(valores.size()), ESCALA_CALCULO, RoundingMode.HALF_UP));
    }
}
