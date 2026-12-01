package com.example.eureka.parametros.infrastructure.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

/** Umbral vigente de disparo de la autoevaluación y su rango válido (RF-11b) */
public record UmbralAutoevaluacionDTO(BigDecimal umbral, BigDecimal minimo, BigDecimal maximo, BigDecimal paso,
                                      Instant fechaActualizacion, Integer idUsuarioActualizacion) {
}
