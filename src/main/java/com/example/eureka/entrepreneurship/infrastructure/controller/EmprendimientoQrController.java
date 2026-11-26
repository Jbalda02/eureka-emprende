package com.example.eureka.entrepreneurship.infrastructure.controller;

import com.example.eureka.entrepreneurship.infrastructure.dto.response.QrResolucionDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.response.QrTokenDTO;
import com.example.eureka.entrepreneurship.port.in.EmprendimientoQrService;
import com.example.eureka.shared.util.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Código QR permanente de cada emprendimiento (RF-06, RF-07, RF-09). Obtener y regenerar el token:
 * dueño del emprendimiento o ADMINISTRADOR (RNF-03; el control de propiedad lo hace el servicio).
 * Resolver un token escaneado: público. Contrato: docs/api/qr.md.
 */
@RestController
@RequestMapping("/v1/qr")
@RequiredArgsConstructor
public class EmprendimientoQrController {

    private final EmprendimientoQrService qrService;

    @GetMapping("/emprendimiento/{idEmprendimiento}")
    @PreAuthorize("isAuthenticated()")
    public QrTokenDTO obtener(@PathVariable Integer idEmprendimiento,
                              @AuthenticationPrincipal CustomUserDetails usuario) {
        return new QrTokenDTO(qrService.obtenerToken(idEmprendimiento, usuario));
    }

    @PostMapping("/emprendimiento/{idEmprendimiento}/regenerar")
    @PreAuthorize("isAuthenticated()")
    public QrTokenDTO regenerar(@PathVariable Integer idEmprendimiento,
                                @AuthenticationPrincipal CustomUserDetails usuario) {
        return new QrTokenDTO(qrService.regenerar(idEmprendimiento, usuario));
    }

    /** Público: lo llama la página que abre el QR escaneado, sin sesión */
    @GetMapping("/{token}")
    public QrResolucionDTO resolver(@PathVariable String token) {
        return new QrResolucionDTO(qrService.resolverToken(token));
    }
}
