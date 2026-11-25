package com.example.eureka.perfil.infrastructure.controller;

import com.example.eureka.perfil.infrastructure.dto.request.ActualizarPerfilRequestDTO;
import com.example.eureka.perfil.infrastructure.dto.response.FotoPerfilDTO;
import com.example.eureka.perfil.infrastructure.dto.response.PerfilUsuarioResponseDTO;
import com.example.eureka.perfil.port.in.FotoPerfilService;
import com.example.eureka.perfil.port.in.PerfilService;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.util.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Perfil del usuario autenticado (RF-01, RF-02, RF-03). Contrato: docs/api/perfil.md. Las rutas no
 * reciben id: siempre se opera sobre el usuario del token, así nadie accede al perfil de otro (RNF-03).
 */
@RestController
@RequestMapping("/v1/usuarios/perfil")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class PerfilController {

    private final PerfilService perfilService;
    private final FotoPerfilService fotoPerfilService;

    @GetMapping
    public PerfilUsuarioResponseDTO obtener(@AuthenticationPrincipal CustomUserDetails principal) {
        return perfilService.obtener(idDe(principal));
    }

    @PutMapping
    public PerfilUsuarioResponseDTO actualizar(@AuthenticationPrincipal CustomUserDetails principal,
                                               @Valid @RequestBody ActualizarPerfilRequestDTO datos,
                                               @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false)
                                               String autorizacion) {
        String token = autorizacion != null && autorizacion.startsWith("Bearer ")
                ? autorizacion.substring("Bearer ".length()).trim() : null;
        return perfilService.actualizar(idDe(principal), datos, token);
    }

    @GetMapping("/foto")
    public FotoPerfilDTO obtenerFoto(@AuthenticationPrincipal CustomUserDetails principal) {
        return fotoPerfilService.obtener(idDe(principal));
    }

    @PostMapping(value = "/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public FotoPerfilDTO cargarFoto(@AuthenticationPrincipal CustomUserDetails principal,
                                    @RequestParam("foto") MultipartFile foto) {
        return fotoPerfilService.cargar(idDe(principal), foto);
    }

    @DeleteMapping("/foto")
    public ResponseEntity<Void> eliminarFoto(@AuthenticationPrincipal CustomUserDetails principal) {
        fotoPerfilService.eliminar(idDe(principal));
        return ResponseEntity.noContent().build();
    }

    private static Integer idDe(CustomUserDetails principal) {
        if (principal == null || principal.getUsuario() == null || principal.getUsuario().getId() == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
        return principal.getUsuario().getId();
    }
}
