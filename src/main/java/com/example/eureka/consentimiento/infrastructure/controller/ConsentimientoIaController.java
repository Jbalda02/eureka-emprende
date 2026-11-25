package com.example.eureka.consentimiento.infrastructure.controller;

import com.example.eureka.consentimiento.infrastructure.dto.request.RegistrarConsentimientoRequestDTO;
import com.example.eureka.consentimiento.infrastructure.dto.response.DocumentoConsentimientoDTO;
import com.example.eureka.consentimiento.infrastructure.dto.response.EstadoConsentimientoDTO;
import com.example.eureka.consentimiento.infrastructure.dto.response.RegistroConsentimientoDTO;
import com.example.eureka.consentimiento.port.in.ConsentimientoIaService;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.util.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Consentimiento para el tratamiento de datos mediante IA (RF-38, RNF-16). El emprendedor decide sobre
 * sus propios datos: las rutas no reciben id salvo la de auditoría (solo ADMINISTRADOR).
 * Contrato: docs/api/consentimiento-ia.md.
 */
@RestController
@RequestMapping("/v1/consentimiento-ia")
@RequiredArgsConstructor
public class ConsentimientoIaController {

    private final ConsentimientoIaService consentimientoIaService;

    @GetMapping("/documento")
    @PreAuthorize("isAuthenticated()")
    public DocumentoConsentimientoDTO documento() {
        return consentimientoIaService.documentoVigente();
    }

    @GetMapping("/estado")
    @PreAuthorize("hasRole('EMPRENDEDOR')")
    public EstadoConsentimientoDTO estado(@AuthenticationPrincipal CustomUserDetails principal) {
        return consentimientoIaService.estado(idDe(principal));
    }

    @PostMapping
    @PreAuthorize("hasRole('EMPRENDEDOR')")
    public ResponseEntity<EstadoConsentimientoDTO> registrar(@AuthenticationPrincipal CustomUserDetails principal,
                                                             @Valid @RequestBody RegistrarConsentimientoRequestDTO datos) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(consentimientoIaService.registrar(idDe(principal), datos.getVersion(), datos.getAceptado()));
    }

    @DeleteMapping
    @PreAuthorize("hasRole('EMPRENDEDOR')")
    public EstadoConsentimientoDTO revocar(@AuthenticationPrincipal CustomUserDetails principal) {
        return consentimientoIaService.revocar(idDe(principal));
    }

    @GetMapping("/historial")
    @PreAuthorize("hasRole('EMPRENDEDOR')")
    public List<RegistroConsentimientoDTO> historial(@AuthenticationPrincipal CustomUserDetails principal) {
        return consentimientoIaService.historial(idDe(principal));
    }

    @GetMapping("/admin/usuarios/{idUsuario}/historial")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public List<RegistroConsentimientoDTO> historialDeUsuario(@PathVariable Integer idUsuario) {
        return consentimientoIaService.historialDeUsuario(idUsuario);
    }

    private static Integer idDe(CustomUserDetails principal) {
        if (principal == null || principal.getUsuario() == null || principal.getUsuario().getId() == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
        return principal.getUsuario().getId();
    }
}
