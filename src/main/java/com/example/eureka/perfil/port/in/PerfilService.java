package com.example.eureka.perfil.port.in;

import com.example.eureka.perfil.infrastructure.dto.request.ActualizarPerfilRequestDTO;
import com.example.eureka.perfil.infrastructure.dto.response.PerfilUsuarioResponseDTO;

/**
 * Perfil del usuario autenticado: datos básicos, foto y atributos de emprendedor (RF-01, RF-02, RF-03).
 * Siempre opera sobre el usuario del token: nunca recibe el id de otro usuario.
 */
public interface PerfilService {

    PerfilUsuarioResponseDTO obtener(Integer idUsuario);

    /**
     * Guardar el formulario completo. Si cambia el correo (sin distinguir mayúsculas), la respuesta trae un
     * JWT nuevo con el mismo inicio de sesión y vencimiento que {@code tokenActual}
     */
    PerfilUsuarioResponseDTO actualizar(Integer idUsuario, ActualizarPerfilRequestDTO datos, String tokenActual);
}
