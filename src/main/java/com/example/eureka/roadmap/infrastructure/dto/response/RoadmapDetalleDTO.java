package com.example.eureka.roadmap.infrastructure.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * Roadmap vigente de un emprendimiento con sus fases y tareas (contrato: docs/api/roadmap.md, sección 1).
 *
 * @param origen IA, PLANTILLA o HEREDADO
 */
public record RoadmapDetalleDTO(Long id, Integer idEmprendimiento, String nombreEmprendimiento, Integer version,
                                boolean vigente, Instant fechaGeneracion, String origen, boolean degradado,
                                String mensajeContingencia, String proveedor, String modelo, AvanceDTO avance,
                                FaseActualDTO faseActual, SiguienteTareaDTO siguienteTarea, List<FaseDTO> fases) {

    public record AvanceDTO(int totalTareas, int completadas, double porcentaje) {
    }

    public record FaseActualDTO(Integer orden, String nombre) {
    }

    public record SiguienteTareaDTO(Long id, String titulo) {
    }

    public record FaseDTO(Long id, Integer orden, String nombre, String objetivo, AvanceDTO avance,
                          List<TareaDTO> tareas) {
    }

    /**
     * Respuesta de PATCH estado y PUT retroalimentación: los campos de {@link TareaDTO} más el avance
     * recalculado de su fase y del roadmap
     */
    public record TareaActualizadaDTO(Long id, Integer orden, String titulo, String descripcion, String tipoVerificacion,
                                      String hito, String descripcionHito, String estado, String completadaPor,
                                      Instant fechaCompletada, String retroalimentacion, Long idFase,
                                      AvanceDTO avanceFase, AvanceDTO avanceRoadmap) {
    }

    public record TareaDTO(Long id, Integer orden, String titulo, String descripcion, String tipoVerificacion,
                           String hito, String descripcionHito, String estado, String completadaPor,
                           Instant fechaCompletada, String retroalimentacion) {
    }
}
