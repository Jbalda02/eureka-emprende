package com.example.eureka.entrepreneurship.infrastructure.controller;

import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.port.in.MultimediaService;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.util.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Imágenes de un emprendimiento. Los errores usan el cuerpo uniforme de docs/api/errores.md (antes
 * {"error": ...} con 500). Agregar o borrar imágenes exige ser el dueño del emprendimiento o
 * ADMINISTRADOR (RNF-03; antes bastaba cualquier sesión)
 */
@Slf4j
@RestController
@RequestMapping("/v1/emprendimientos/{emprendimientoId}/multimedia")
@RequiredArgsConstructor
public class MultimediaEmprendimientoController {

    private final MultimediaService multimediaService;
    private final IEmprendimientosRepository emprendimientosRepository;

    /**
     * Agregar una imagen al emprendimiento
     */
    @PostMapping
    public ResponseEntity<?> agregarImagen(
            @PathVariable Integer emprendimientoId,
            @RequestParam("archivo") MultipartFile archivo,
            @RequestParam("tipo") String tipo,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        verificarDueno(emprendimientoId, userDetails);
        multimediaService.agregarImagen(emprendimientoId, archivo, tipo);
        return ResponseEntity.ok(Map.of("mensaje", "Imagen agregada exitosamente"));
    }

    /**
     * Agregar múltiples imágenes al emprendimiento
     */
    @PostMapping("/multiple")
    public ResponseEntity<?> agregarImagenes(
            @PathVariable Integer emprendimientoId,
            @RequestParam("archivos") List<MultipartFile> archivos,
            @RequestParam("tipos") List<String> tipos,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        verificarDueno(emprendimientoId, userDetails);
        multimediaService.agregarImagenes(emprendimientoId, archivos, tipos);
        return ResponseEntity.ok(Map.of("mensaje", archivos.size() + " imágenes agregadas exitosamente"));
    }

    /**
     * Eliminar una imagen del emprendimiento
     */
    @DeleteMapping("/{multimediaId}")
    public ResponseEntity<?> eliminarImagen(
            @PathVariable Integer emprendimientoId,
            @PathVariable Long multimediaId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        verificarDueno(emprendimientoId, userDetails);
        multimediaService.eliminarImagen(emprendimientoId, multimediaId);
        return ResponseEntity.ok(Map.of("mensaje", "Imagen eliminada exitosamente"));
    }

    /**
     * Obtener todas las imágenes de un emprendimiento
     */
    @GetMapping
    public ResponseEntity<?> obtenerImagenes(@PathVariable Integer emprendimientoId) {
        return ResponseEntity.ok(multimediaService.obtenerMultimedia(emprendimientoId));
    }

    /**
     * Obtener imágenes por tipo (LOGO, PORTADA, GALERIA)
     */
    @GetMapping("/tipo/{tipo}")
    public ResponseEntity<?> obtenerImagenesPorTipo(
            @PathVariable Integer emprendimientoId,
            @PathVariable String tipo) {
        return ResponseEntity.ok(multimediaService.obtenerMultimediaPorTipo(emprendimientoId, tipo));
    }

    private void verificarDueno(Integer emprendimientoId, CustomUserDetails userDetails) {
        if (userDetails == null || userDetails.getUsuario() == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
        boolean administrador = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMINISTRADOR"::equals);
        if (administrador) {
            return;
        }
        Emprendimientos emprendimiento = emprendimientosRepository.findById(emprendimientoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Emprendimiento no encontrado con ID: " + emprendimientoId));
        if (emprendimiento.getUsuarios() == null
                || !Objects.equals(emprendimiento.getUsuarios().getId(), userDetails.getUsuario().getId())) {
            throw new AccesoDenegadoException("No tienes permiso para modificar las imágenes de este emprendimiento");
        }
    }
}
