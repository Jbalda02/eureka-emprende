package com.example.eureka.auth.infrastructure.dto.response;

import java.time.Instant;

/**
 * Respuesta de POST /v1/auth/renovar-sesion (RF-39). {@code jwtToken} es el mismo campo que devuelve el
 * login, para que el frontend reutilice su código
 */
public record SesionRenovadaDTO(String jwtToken, Instant expiraEn, Instant inicioSesion, Instant renovableHasta) {
}
