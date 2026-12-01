package com.example.eureka.roadmap.port.in;

import com.example.eureka.roadmap.domain.model.EstadoTarea;
import com.example.eureka.roadmap.domain.model.Retroalimentacion;
import com.example.eureka.roadmap.domain.model.Roadmap;
import com.example.eureka.roadmap.infrastructure.dto.response.HitoDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.MisRoadmapsDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.RoadmapDetalleDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Roadmap adaptativo (RF-12 a RF-17). Contrato: docs/api/roadmap.md. Solo el dueño del emprendimiento o un
 * ADMINISTRADOR (403 si no, RNF-03). Generar y regenerar exigen el consentimiento del dueño (RF-38).
 */
public interface RoadmapService {

    /** Roadmap vigente con los hitos reevaluados; si solo hay uno de la v1, se devuelve como HEREDADO. 404 si no hay */
    RoadmapDetalleDTO obtener(Integer idEmprendimiento);

    /** Primera versión. 409 CONFLICTO si ya hay una vigente */
    RoadmapDetalleDTO generar(Integer idEmprendimiento);

    /** Versión nueva a pedido (RF-14); la anterior queda como histórico */
    RoadmapDetalleDTO regenerar(Integer idEmprendimiento);

    /** POST /v1/roadmap/save (obsoleto): el vigente, el heredado o, si no hay ninguno, uno nuevo */
    RoadmapDetalleDTO obtenerOGenerar(Integer idEmprendimiento);

    /** Roadmaps de los emprendimientos del usuario autenticado (RF-16) */
    MisRoadmapsDTO misRoadmaps();

    /** Marcar o desmarcar una tarea MANUAL propia. 409 TAREA_AUTOMATICA si es HITO */
    RoadmapDetalleDTO.TareaActualizadaDTO cambiarEstadoTarea(Long idTarea, EstadoTarea estado);

    /** RF-17: UTIL, NO_APLICA o null para quitarla */
    RoadmapDetalleDTO.TareaActualizadaDTO registrarRetroalimentacion(Long idTarea, Retroalimentacion valor);

    List<HitoDTO> hitos();

    /** Tabla heredada (solo ADMINISTRADOR) */
    Page<Roadmap> findAll(Pageable pageable);
}
