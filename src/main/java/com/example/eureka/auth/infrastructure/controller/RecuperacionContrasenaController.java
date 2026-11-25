package com.example.eureka.auth.infrastructure.controller;

import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.auth.infrastructure.dto.request.RestablecerContrasenaDTO;
import com.example.eureka.auth.infrastructure.dto.request.SolicitudRecuperacionDTO;
import com.example.eureka.auth.infrastructure.dto.response.MensajeResponseDTO;
import com.example.eureka.auth.port.in.RecuperacionContrasenaService;
import com.example.eureka.shared.logging.RegistroOperacion;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints públicos de recuperación de contraseña (RF-36). Contrato en
 * {@code docs/api/recuperacion-contrasena.md} del repositorio principal. Los errores (400 con
 * {@code codigo}) los traduce {@code GlobalExceptionHandler}.
 */
@Slf4j
@RestController
@RequestMapping("/v1/auth")
@RequiredArgsConstructor
public class RecuperacionContrasenaController {

    static final String MENSAJE_SOLICITUD =
            "Si el correo está registrado, recibirás un enlace para restablecer tu contraseña. "
                    + "El enlace vence en 30 minutos.";
    static final String MENSAJE_RESTABLECIDA =
            "Tu contraseña se actualizó correctamente. Ya puedes iniciar sesión.";

    private final RecuperacionContrasenaService recuperacionContrasenaService;
    private final LimiteSolicitudesRecuperacion limite;

    /**
     * Responde siempre 200 con el mismo mensaje, exista o no el correo, e incluso cuando se supera el
     * límite de frecuencia por correo o por IP: en ese caso no se envía correo y queda el log
     * resultado=limitado
     */
    @PostMapping("/recuperar-contrasena")
    public ResponseEntity<MensajeResponseDTO> solicitarRecuperacion(@Valid @RequestBody SolicitudRecuperacionDTO dto,
                                                                    HttpServletRequest request) {
        if (!limite.permitir(dto.getCorreo(), request.getRemoteAddr())) {
            RegistroOperacion.warn(log, "auth", "solicitar_recuperacion_contrasena", "limitado", null);
            return ResponseEntity.ok(new MensajeResponseDTO(MENSAJE_SOLICITUD));
        }
        try {
            recuperacionContrasenaService.solicitarRecuperacion(dto.getCorreo());
        } catch (RuntimeException e) {
            // Ni siquiera un fallo interno debe distinguir la respuesta para un correo registrado
            RegistroOperacion.error(log, "auth", "solicitar_recuperacion_contrasena", "error_interno", null, e);
        }
        return ResponseEntity.ok(new MensajeResponseDTO(MENSAJE_SOLICITUD));
    }

    @PostMapping("/restablecer-contrasena")
    public ResponseEntity<MensajeResponseDTO> restablecerContrasena(@Valid @RequestBody RestablecerContrasenaDTO dto) {
        recuperacionContrasenaService.restablecerContrasena(dto.getToken(), dto.getNuevaContrasena());
        return ResponseEntity.ok(new MensajeResponseDTO(MENSAJE_RESTABLECIDA));
    }
}
