package com.example.eureka.auth.infrastructure.controller;

import com.example.eureka.auth.infrastructure.dto.response.SesionRenovadaDTO;
import com.example.eureka.auth.port.in.SesionService;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.util.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Renovación de sesión (RF-39). Contrato: docs/api/sesion.md. Exige un JWT válido y todavía no vencido:
 * con uno vencido la cadena de seguridad responde 401 SESION_EXPIRADA antes de llegar aquí.
 */
@RestController
@RequestMapping("/v1/auth")
@RequiredArgsConstructor
public class SesionController {

    private static final String PREFIJO_BEARER = "Bearer ";

    private final SesionService sesionService;

    @PostMapping("/renovar-sesion")
    @PreAuthorize("isAuthenticated()")
    public SesionRenovadaDTO renovar(@AuthenticationPrincipal CustomUserDetails usuario,
                                     @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacion) {
        if (autorizacion == null || !autorizacion.startsWith(PREFIJO_BEARER)) {
            throw new NoAutenticadoException("Debes iniciar sesión para acceder a este recurso");
        }
        return sesionService.renovar(usuario, autorizacion.substring(PREFIJO_BEARER.length()).trim());
    }
}
