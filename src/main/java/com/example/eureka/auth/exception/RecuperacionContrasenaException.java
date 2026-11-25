package com.example.eureka.auth.exception;

import com.example.eureka.shared.exception.BusinessException;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Error de negocio del restablecimiento de contraseña: siempre 400 y con el nombre del motivo como
 * {@code codigo} de la respuesta, para que el frontend decida qué mostrar sin depender del texto.
 */
@Getter
public class RecuperacionContrasenaException extends BusinessException {

    private final Motivo motivo;

    public RecuperacionContrasenaException(Motivo motivo, String message) {
        super(HttpStatus.BAD_REQUEST, motivo.name(), message);
        this.motivo = motivo;
    }

    public enum Motivo {
        TOKEN_INVALIDO,
        TOKEN_VENCIDO,
        TOKEN_USADO,
        CONTRASENA_DEBIL
    }
}
