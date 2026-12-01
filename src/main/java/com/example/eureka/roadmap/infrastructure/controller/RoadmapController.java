package com.example.eureka.roadmap.infrastructure.controller;

import com.example.eureka.roadmap.domain.model.Roadmap;
import com.example.eureka.roadmap.infrastructure.dto.RoadmapDTO;
import com.example.eureka.roadmap.infrastructure.dto.request.CambiarEstadoTareaRequestDTO;
import com.example.eureka.roadmap.infrastructure.dto.request.RetroalimentacionRequestDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.HitoDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.MisRoadmapsDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.RoadmapDetalleDTO;
import com.example.eureka.roadmap.port.in.RoadmapService;
import com.example.eureka.shared.exception.BusinessException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Roadmap adaptativo con IA (RF-12 a RF-17). Contrato: docs/api/roadmap.md. La propiedad del
 * emprendimiento o de la tarea la verifica el servicio (403 si es ajena).
 */
@RestController
@RequestMapping("/v1/roadmap")
@RequiredArgsConstructor
public class RoadmapController {

    private final RoadmapService roadmapService;

    /** Todos los roadmaps heredados: solo ADMINISTRADOR (RNF-03) */
    @GetMapping
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<Page<Roadmap>> findAll(@org.springdoc.core.annotations.ParameterObject Pageable pageable) {
        return ResponseEntity.ok(roadmapService.findAll(pageable));
    }

    /** Dueño o ADMINISTRADOR; no usa la IA */
    @GetMapping("/emprendimiento/{idEmprendimiento}")
    @PreAuthorize("isAuthenticated()")
    public RoadmapDetalleDTO obtener(@PathVariable Integer idEmprendimiento) {
        return roadmapService.obtener(idEmprendimiento);
    }

    /** Dueño o ADMINISTRADOR; exige el consentimiento del dueño (RF-38) */
    @PostMapping("/emprendimiento/{idEmprendimiento}/generar")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<RoadmapDetalleDTO> generar(@PathVariable Integer idEmprendimiento) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roadmapService.generar(idEmprendimiento));
    }

    /** RF-14: siempre una acción explícita */
    @PostMapping("/emprendimiento/{idEmprendimiento}/regenerar")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<RoadmapDetalleDTO> regenerar(@PathVariable Integer idEmprendimiento) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roadmapService.regenerar(idEmprendimiento));
    }

    /** RF-16 */
    @GetMapping("/mis-roadmaps")
    @PreAuthorize("hasRole('EMPRENDEDOR')")
    public MisRoadmapsDTO misRoadmaps() {
        return roadmapService.misRoadmaps();
    }

    @PatchMapping("/tareas/{idTarea}/estado")
    @PreAuthorize("hasRole('EMPRENDEDOR')")
    public RoadmapDetalleDTO.TareaActualizadaDTO cambiarEstado(@PathVariable Long idTarea,
                                                    @Valid @RequestBody CambiarEstadoTareaRequestDTO datos) {
        return roadmapService.cambiarEstadoTarea(idTarea, datos.getEstado());
    }

    /** RF-17 */
    @PutMapping("/tareas/{idTarea}/retroalimentacion")
    @PreAuthorize("hasRole('EMPRENDEDOR')")
    public RoadmapDetalleDTO.TareaActualizadaDTO retroalimentacion(@PathVariable Long idTarea,
                                                        @RequestBody RetroalimentacionRequestDTO datos) {
        return roadmapService.registrarRetroalimentacion(idTarea, datos.getValor());
    }

    @GetMapping("/hitos")
    @PreAuthorize("isAuthenticated()")
    public List<HitoDTO> hitos() {
        return roadmapService.hitos();
    }

    /**
     * Obsoleto (se mantiene por compatibilidad): devuelve el roadmap vigente o, si no hay, lo genera. Ya no
     * regenera cuando cambia la descripción (RF-14)
     */
    @Deprecated
    @PostMapping("/save")
    @PreAuthorize("isAuthenticated()")
    public RoadmapDetalleDTO save(@RequestBody RoadmapDTO roadmap) {
        if (roadmap == null || roadmap.getIdEmprendimiento() == null) {
            throw new BusinessException("El emprendimiento es obligatorio");
        }
        return roadmapService.obtenerOGenerar(roadmap.getIdEmprendimiento());
    }
}
