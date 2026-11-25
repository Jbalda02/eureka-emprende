package com.example.eureka.auth.infrastructure.controller;

import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.auth.infrastructure.dto.UsuarioPerfilDTO;
import com.example.eureka.auth.infrastructure.dto.converter.UsuarioConverter;
import com.example.eureka.auth.port.in.UsuariosService;
import com.example.eureka.auth.domain.Usuarios;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.web.bind.annotation.*;

import java.util.Objects;

@RestController
@RequestMapping("/v1/usuarios")
@RequiredArgsConstructor
public class UsuariosController {

    /** Autoridad que JwtUserDetailsService asigna al rol ADMINISTRADOR (prefijo ROLE_ de Spring) */
    private static final String AUTORIDAD_ADMINISTRADOR = "ROLE_ADMINISTRADOR";

    private final UsuariosService usuariosServiceImpl;
    private final UsuarioConverter usuarioConverter;

    /**
     * Crea un usuario con el rol que venga en el cuerpo (incluido ADMINISTRADOR): solo un administrador
     * puede usarlo. Antes bastaba cualquier sesión, y un EMPRENDEDOR podía crear administradores (RNF-03).
     * El frontend no lo usa; el registro de emprendedores es POST /v1/auth/register
     */
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PostMapping
    public Usuarios createUsuario(@RequestBody Usuarios usuario) {
        return usuariosServiceImpl.crearUsuario(usuario);
    }

    @GetMapping("/perfil")
    public ResponseEntity<UsuarioPerfilDTO> obtenerPerfilUsuario(Authentication authentication) {
        // Validar que la autenticación no sea null
        if (authentication == null || authentication.getName() == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }

        String email = authentication.getName();
        UsuarioPerfilDTO perfil = usuariosServiceImpl.obtenerUsuarioPorEmail(email);
        return ResponseEntity.ok(perfil);
    }

    @PutMapping("/{id}")
    public UsuarioPerfilDTO updateUsuario(@PathVariable Integer id,
                                          @RequestBody UsuarioPerfilDTO dto,
                                          Authentication authentication) {

        if (authentication == null || authentication.getName() == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }

        String emailAutenticado = authentication.getName();
        Usuarios usuarioAutenticado = usuariosServiceImpl.findByEmail(emailAutenticado);
        if (usuarioAutenticado == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }

        boolean esAdmin = esAdministrador(authentication);
        if (!esAdmin && !usuarioAutenticado.getId().equals(id)) {
            throw new AccesoDenegadoException("No tienes permiso para editar este usuario");
        }

        // Cargar usuario real de BD
        Usuarios usuarioBD = usuariosServiceImpl.obtenerUsuarioPorId(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));

        // Mapear solo campos editables desde el DTO
        usuarioBD.setNombre(dto.getNombre());
        usuarioBD.setApellido(dto.getApellido());
        usuarioBD.setGenero(dto.getGenero());
        usuarioBD.setCorreo(dto.getCorreo());
        usuarioBD.setFechaNacimiento(dto.getFechaNacimiento());

        // Mantener campos controlados por el sistema
        usuarioBD.setActivo(usuarioBD.getActivo());
        usuarioBD.setFechaRegistro(usuarioBD.getFechaRegistro());
        Usuarios actualizado = usuariosServiceImpl.actualizarUsuario(usuarioBD);
        return usuarioConverter.toPerfilDTO(actualizado);
    }

    @PutMapping("/{id}/inactivate")
    public void inactivateUsuario(@PathVariable Integer id, Authentication authentication) {
        // Validar autenticación
        if (authentication == null || authentication.getName() == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }

        // Solo ADMIN puede inactivar usuarios
        if (!esAdministrador(authentication)) {
            throw new AccesoDenegadoException("Solo los administradores pueden inactivar usuarios");
        }

        usuariosServiceImpl.inactivarUsuario(id);
    }

    @PutMapping("/{id}/activate")
    public void activateUsuario(@PathVariable Integer id, Authentication authentication) {
        // Validar autenticación
        if (authentication == null || authentication.getName() == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }

        // Solo ADMIN puede activar usuarios
        if (!esAdministrador(authentication)) {
            throw new AccesoDenegadoException("Solo los administradores pueden activar usuarios");
        }

        usuariosServiceImpl.activarUsuario(id);
    }

    /**
     * Por la autoridad que Spring Security asignó al principal (la misma que usa hasRole('ADMINISTRADOR')),
     * no por el nombre del rol en la base. Antes se comparaba getRol().getNombre() con "ROLE_ADMINISTRADOR",
     * pero la base guarda "ADMINISTRADOR": esAdmin era siempre falso y un administrador recibía 403
     */
    private static boolean esAdministrador(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(AUTORIDAD_ADMINISTRADOR::equals);
    }
}