package com.example.eureka.shared.mail;

/**
 * El servidor de correo configurado no aceptó el mensaje
 */
public class CorreoException extends RuntimeException {

    public CorreoException(String message, Throwable cause) {
        super(message, cause);
    }
}
