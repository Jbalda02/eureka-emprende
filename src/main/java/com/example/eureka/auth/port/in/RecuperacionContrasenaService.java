package com.example.eureka.auth.port.in;

/**
 * Recuperación de contraseña mediante enlace enviado al correo registrado (RF-36).
 */
public interface RecuperacionContrasenaService {

    /**
     * Si el correo pertenece a un usuario activo, invalidar sus enlaces pendientes, emitir uno nuevo
     * y enviarlo por correo. Nunca informa al llamador si el correo existe.
     */
    void solicitarRecuperacion(String correo);

    /**
     * Cambiar la contraseña con un token vigente y no usado, y consumir el token
     *
     * @throws com.example.eureka.auth.exception.RecuperacionContrasenaException si el token no es
     *         válido, venció o ya se usó, o si la contraseña no cumple la política
     */
    void restablecerContrasena(String token, String nuevaContrasena);
}
