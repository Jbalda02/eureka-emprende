package com.example.eureka.entrepreneurship.infrastructure.controller;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.infrastructure.dto.response.EmprendimientoListadoResponseDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.shared.VistaEmprendedorDTO;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.entrepreneurship.port.in.EmprendimientoService;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.util.CustomUserDetails;
import com.example.eureka.shared.util.PageResponseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * Emprendimientos del usuario autenticado. Los errores usan el cuerpo uniforme de
 * docs/api/errores.md (antes {"error": ...} con 500).
 */
@Slf4j
@RestController
@RequestMapping("/v1/mi-emprendimiento")
@RequiredArgsConstructor
public class MiEmprendimientoController {

    private final EmprendimientoService emprendimientoService;
    private final IEmprendimientosRepository emprendimientosRepository;

    /**
     * Obtener todos los emprendimientos de un usuario autenticado
     */
    @GetMapping("/mis-emprendimientos")
    public ResponseEntity<PageResponseDTO<EmprendimientoListadoResponseDTO>> obtenerEmprendimientosPorUsuario(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Pageable pageable) {
        Page<EmprendimientoListadoResponseDTO> page =
                emprendimientoService.obtenerEmprendimientosPorUsuario(usuarioDe(userDetails), pageable);
        return ResponseEntity.ok(PageResponseDTO.fromPage(page));
    }

    /**
     * Obtener mi emprendimiento (emprendedor - incluye datos pendientes si existen)
     */
    @GetMapping("/{id}/mi-emprendimiento")
    public ResponseEntity<VistaEmprendedorDTO> obtenerMiEmprendimiento(
            @PathVariable Integer id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        Usuarios usuario = usuarioDe(userDetails);
        Emprendimientos emprendimiento = emprendimientosRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Emprendimiento no encontrado"));
        if (emprendimiento.getUsuarios() == null
                || !Objects.equals(emprendimiento.getUsuarios().getId(), usuario.getId())) {
            throw new AccesoDenegadoException("No tienes acceso a este emprendimiento");
        }
        return ResponseEntity.ok(emprendimientoService.obtenerVistaEmprendedor(id));
    }

    private static Usuarios usuarioDe(CustomUserDetails userDetails) {
        if (userDetails == null || userDetails.getUsuario() == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
        return userDetails.getUsuario();
    }
}
