package com.example.eureka.entrepreneurship.infrastructure.dto.response;

/** Token público del QR de un emprendimiento: el frontend arma con él la URL que codifica el QR */
public record QrTokenDTO(String token) {
}
