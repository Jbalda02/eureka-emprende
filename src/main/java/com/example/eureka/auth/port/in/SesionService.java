package com.example.eureka.auth.port.in;

import com.example.eureka.auth.infrastructure.dto.response.SesionRenovadaDTO;
import com.example.eureka.shared.util.CustomUserDetails;

/**
 * Renovación de la sesión antes de que venza el JWT (RF-39)
 */
public interface SesionService {

    /**
     * Emitir un JWT nuevo para el usuario del token vigente.
     *
     * @throws com.example.eureka.shared.exception.NoAutenticadoException 401 si la cuenta está inactiva o
     *         si el token es anterior a un restablecimiento de contraseña (no se "lava" la sesión cerrada)
     * @throws com.example.eureka.shared.exception.BusinessException 403 SESION_NO_RENOVABLE si la sesión
     *         alcanzó su duración máxima desde el login
     */
    SesionRenovadaDTO renovar(CustomUserDetails usuario, String tokenActual);
}
