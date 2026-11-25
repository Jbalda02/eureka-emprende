package com.example.eureka.shared.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatusCode;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Cuerpo uniforme de todos los errores de la API: {@code {status, codigo, message, timestamp}} y,
 * solo en los 400 DATOS_INVALIDOS que se pueden atribuir a campos, {@code errores: [{campo, mensaje}]}.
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

    /** Opcional: ausente del JSON cuando no hay errores por campo */
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<ErrorDeCampo> errores;

    /** Un error de validación atribuido a un campo del cuerpo o a un parámetro */
    public record ErrorDeCampo(String campo, String mensaje) {
    }

    public static RespuestaError de(HttpStatusCode status, String codigo, String message) {
        return de(status, codigo, message, null);
    }

    public static RespuestaError de(HttpStatusCode status, String codigo, String message, List<ErrorDeCampo> errores) {
        return new RespuestaError(status.value(), codigo, message, LocalDateTime.now(),
                errores == null || errores.isEmpty() ? null : List.copyOf(errores));
    }
}
