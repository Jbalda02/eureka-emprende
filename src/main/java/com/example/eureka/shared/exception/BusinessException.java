package com.example.eureka.shared.exception;

import org.springframework.http.HttpStatus;

import java.util.Objects;

/**
 * Error de negocio con el código HTTP y el código estable que debe recibir el cliente.
 * Sin indicar nada es un 400 {@code SOLICITUD_INVALIDA}; para los casos más comunes existen
 * {@link RecursoNoEncontradoException} (404), {@link AccesoDenegadoException} (403) y
 * {@link NoAutenticadoException} (401). Lo traduce {@link GlobalExceptionHandler}.
 */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String codigo;

    public BusinessException(String message) {
        this(HttpStatus.BAD_REQUEST, CodigoError.SOLICITUD_INVALIDA, message, null);
    }

    public BusinessException(String message, Throwable cause) {
        this(HttpStatus.BAD_REQUEST, CodigoError.SOLICITUD_INVALIDA, message, cause);
    }

    public BusinessException(HttpStatus status, String codigo, String message) {
        this(status, codigo, message, null);
    }

    public BusinessException(HttpStatus status, String codigo, String message, Throwable cause) {
        super(message, cause);
        this.status = Objects.requireNonNull(status, "status");
        this.codigo = codigo == null ? CodigoError.porEstado(status) : codigo;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCodigo() {
        return codigo;
    }
}
