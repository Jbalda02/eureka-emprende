package com.example.eureka.auth.infrastructure.controller;

import com.example.eureka.perfil.domain.ReglasPerfil;
import com.example.eureka.perfil.infrastructure.dto.request.DatosBasicosPerfilRequestDTO;
import com.example.eureka.shared.enums.Genero;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.BusinessException;
import jakarta.validation.Valid;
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

    // GET /v1/usuarios/perfil se movió a perfil/PerfilController (RF-01, RF-02, RF-03): ahora incluye la
    // foto y los atributos de emprendedor

    @PutMapping("/{id}")
    public UsuarioPerfilDTO updateUsuario(@PathVariable Integer id,
                                          @Valid @RequestBody DatosBasicosPerfilRequestDTO dto,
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

        // Validaciones que Bean Validation no cubre (RF-03): fecha mínima y correo único
        ReglasPerfil.validarFechaNacimiento(dto.getFechaNacimiento());
        String correo = dto.getCorreo().trim();
        Usuarios otro = usuariosServiceImpl.findByEmail(correo);
        if (otro != null && !Objects.equals(otro.getId(), id)) {
            throw new BusinessException("El correo " + correo + " ya está en uso");
        }

        // Mapear solo campos editables desde el DTO
        usuarioBD.setNombre(dto.getNombre().trim());
        usuarioBD.setApellido(dto.getApellido().trim());
        usuarioBD.setGenero(Genero.fromString(dto.getGenero().trim()));
        // Si solo cambian las mayúsculas se conserva el correo guardado: el token actual sigue valiendo
        if (usuarioBD.getCorreo() == null || !correo.equalsIgnoreCase(usuarioBD.getCorreo().trim())) {
            usuarioBD.setCorreo(correo);
        }
        usuarioBD.setFechaNacimiento(ReglasPerfil.soloFecha(dto.getFechaNacimiento()));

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