package com.example.eureka.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * El recurso pedido (o uno referenciado en la solicitud) no existe: 404
 */
public class RecursoNoEncontradoException extends BusinessException {

    public RecursoNoEncontradoException(String message) {
        super(HttpStatus.NOT_FOUND, CodigoError.RECURSO_NO_ENCONTRADO, message);
    }
}
