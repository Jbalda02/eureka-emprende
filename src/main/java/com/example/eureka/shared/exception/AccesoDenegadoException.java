package com.example.eureka.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * El usuario autenticado no puede acceder al recurso (es ajeno o su rol no alcanza): 403
 */
public class AccesoDenegadoException extends BusinessException {

    public AccesoDenegadoException(String message) {
        super(HttpStatus.FORBIDDEN, CodigoError.ACCESO_DENEGADO, message);
    }
}
