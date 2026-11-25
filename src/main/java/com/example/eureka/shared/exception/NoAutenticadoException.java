package com.example.eureka.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * La operación exige un usuario autenticado y no lo hay: 401
 */
public class NoAutenticadoException extends BusinessException {

    public NoAutenticadoException(String message) {
        super(HttpStatus.UNAUTHORIZED, CodigoError.NO_AUTENTICADO, message);
    }
}
