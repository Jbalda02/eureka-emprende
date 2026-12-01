package com.example.eureka.ia.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Indicadores agregados de un emprendimiento (RF-12, RF-19). Solo totales y promedios: nunca datos de
 * quienes valoraron (RNF-17).
 *
 * @param promedioEstrellas promedio de las preguntas en estrellas (1 a 5) de las valoraciones; null si no hay
 * @param fotoPerfil        el dueño cargó su foto de perfil (solo el dato sí/no; la foto nunca se envía)
 */
public record IndicadoresIa(long visualizaciones, long valoraciones, BigDecimal promedioEstrellas,
                            long autoevaluaciones, LocalDateTime ultimaAutoevaluacion, boolean qrActivo,
                            long imagenes, boolean fotoPerfil) {

    public static final IndicadoresIa VACIOS = new IndicadoresIa(0, 0, null, 0, null, false, 0, false);
}
