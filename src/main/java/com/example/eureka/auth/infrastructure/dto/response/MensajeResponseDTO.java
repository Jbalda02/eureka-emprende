package com.example.eureka.auth.infrastructure.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Respuesta con un único mensaje para el usuario. Usa la clave {@code message}, la misma de los
 * errores y del registro, para que el frontend lea siempre el mismo campo.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MensajeResponseDTO {

    private String message;
}
