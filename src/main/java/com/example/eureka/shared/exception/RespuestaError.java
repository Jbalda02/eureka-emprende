package com.example.eureka.shared.exception;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatusCode;

import java.time.LocalDateTime;

/**
 * Cuerpo uniforme de todos los errores de la API: {@code {status, codigo, message, timestamp}}.
 * Nunca lleva stack trace ni detalles internos (RNF-03, RNF-17).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RespuestaError {

    private int status;
    private String codigo;
    private String message;
    private LocalDateTime timestamp;

    public static RespuestaError de(HttpStatusCode status, String codigo, String message) {
        return new RespuestaError(status.value(), codigo, message, LocalDateTime.now());
    }
}
