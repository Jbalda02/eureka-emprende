package com.example.eureka.roadmap.infrastructure.dto.response;

import java.time.Instant;
import java.util.List;

/** Vista consolidada de los roadmaps del emprendedor (RF-16; docs/api/roadmap.md, sección 4) */
public record MisRoadmapsDTO(RoadmapDetalleDTO.AvanceDTO avanceGlobal, List<EmprendimientoDTO> emprendimientos) {

    /** @param roadmap null si el emprendimiento no tiene roadmap */
    public record EmprendimientoDTO(Integer idEmprendimiento, String nombreEmprendimiento, String estadoEmprendimiento,
                                    ResumenDTO roadmap) {
    }

    public record ResumenDTO(Long id, Integer version, Instant fechaGeneracion, String origen, boolean degradado,
                             RoadmapDetalleDTO.AvanceDTO avance, RoadmapDetalleDTO.FaseActualDTO faseActual,
                             RoadmapDetalleDTO.SiguienteTareaDTO siguienteTarea) {
    }
}
