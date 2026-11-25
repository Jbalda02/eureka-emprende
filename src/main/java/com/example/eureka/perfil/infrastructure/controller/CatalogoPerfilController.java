package com.example.eureka.perfil.infrastructure.controller;

import com.example.eureka.perfil.domain.model.TipoCatalogo;
import com.example.eureka.perfil.infrastructure.dto.request.CatalogoRequestDTO;
import com.example.eureka.perfil.infrastructure.dto.response.CatalogosPerfilDTO;
import com.example.eureka.perfil.infrastructure.dto.response.ElementoCatalogoDTO;
import com.example.eureka.perfil.port.in.CatalogoPerfilService;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Catálogos del perfil de emprendedor (RF-02): lectura para cualquier usuario con sesión y
 * administración solo para ADMINISTRADOR (RNF-03). Contrato: docs/api/catalogos.md.
 */
@RestController
@RequestMapping("/v1/catalogos")
@RequiredArgsConstructor
public class CatalogoPerfilController {

    private static final String AUTORIDAD_ADMINISTRADOR = "ROLE_ADMINISTRADOR";

    private final CatalogoPerfilService catalogoPerfilService;

    @GetMapping("/perfil-emprendedor")
    @PreAuthorize("isAuthenticated()")
    public CatalogosPerfilDTO listarParaFormulario() {
        return catalogoPerfilService.listarParaFormulario();
    }

    @GetMapping("/{tipo}")
    @PreAuthorize("isAuthenticated()")
    public List<ElementoCatalogoDTO> listar(@PathVariable String tipo,
                                            @RequestParam(defaultValue = "false") boolean incluirInactivos,
                                            Authentication authentication) {
        TipoCatalogo catalogo = TipoCatalogo.desdeRuta(tipo);
        if (incluirInactivos && !esAdministrador(authentication)) {
            throw new AccesoDenegadoException("Solo los administradores pueden ver los valores inactivos");
        }
        return catalogoPerfilService.listar(catalogo, incluirInactivos);
    }

    @GetMapping("/{tipo}/{id}")
    @PreAuthorize("isAuthenticated()")
    public ElementoCatalogoDTO obtener(@PathVariable String tipo, @PathVariable Integer id) {
        return catalogoPerfilService.obtener(TipoCatalogo.desdeRuta(tipo), id);
    }

    @PostMapping("/{tipo}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<ElementoCatalogoDTO> crear(@PathVariable String tipo,
                                                     @Valid @RequestBody CatalogoRequestDTO datos) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogoPerfilService.crear(TipoCatalogo.desdeRuta(tipo), datos));
    }

    @PutMapping("/{tipo}/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ElementoCatalogoDTO actualizar(@PathVariable String tipo, @PathVariable Integer id,
                                          @Valid @RequestBody CatalogoRequestDTO datos) {
        return catalogoPerfilService.actualizar(TipoCatalogo.desdeRuta(tipo), id, datos);
    }

    @DeleteMapping("/{tipo}/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<Void> eliminar(@PathVariable String tipo, @PathVariable Integer id) {
        catalogoPerfilService.eliminar(TipoCatalogo.desdeRuta(tipo), id);
        return ResponseEntity.noContent().build();
    }

    private static boolean esAdministrador(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(AUTORIDAD_ADMINISTRADOR::equals);
    }
}
