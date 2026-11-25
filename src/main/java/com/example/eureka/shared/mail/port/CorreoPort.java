package com.example.eureka.shared.mail.port;

import com.example.eureka.shared.mail.CorreoException;

/**
 * Puerto de envío de correo transaccional independiente del proveedor (RNF-19, RNF-20).
 * Ningún módulo de dominio debe conocer el adaptador concreto.
 */
public interface CorreoPort {

    /**
     * Enviar un correo de texto plano al destinatario
     *
     * @throws CorreoException si el servidor de correo no acepta el mensaje
     */
    void enviar(String destinatario, String asunto, String cuerpo);
}
