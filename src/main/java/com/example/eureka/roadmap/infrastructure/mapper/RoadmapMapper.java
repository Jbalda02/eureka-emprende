package com.example.eureka.roadmap.infrastructure.mapper;

import com.example.eureka.ia.domain.model.ModuloIa;
import com.example.eureka.ia.domain.model.TipoFallaIa;
import com.example.eureka.roadmap.domain.model.Roadmap;
import com.example.eureka.roadmap.domain.model.RoadmapTarea;
import com.example.eureka.roadmap.domain.model.RoadmapVersion;
import com.example.eureka.roadmap.domain.service.SeguimientoRoadmap;
import com.example.eureka.roadmap.infrastructure.dto.RoadmapFaseDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.MisRoadmapsDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.RoadmapDetalleDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.RoadmapDetalleDTO.AvanceDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.RoadmapDetalleDTO.FaseActualDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.RoadmapDetalleDTO.FaseDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.RoadmapDetalleDTO.SiguienteTareaDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.RoadmapDetalleDTO.TareaDTO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Entidades del roadmap a los DTO del contrato docs/api/roadmap.md */
@Slf4j
@Component
@RequiredArgsConstructor
public class RoadmapMapper {

    public static final String ORIGEN_HEREDADO = "HEREDADO";
    private static final ZoneId ZONA_HEREDADA = ZoneId.of("America/Guayaquil");

    private final ObjectMapper objectMapper;

    public RoadmapDetalleDTO aDetalle(RoadmapVersion v, String nombreEmprendimiento) {
        List<FaseDTO> fases = v.getFases().stream()
                .map(f -> new FaseDTO(f.getId(), f.getOrden(), f.getNombre(), f.getObjetivo(),
                        avance(SeguimientoRoadmap.avance(f.getTareas())),
                        f.getTareas().stream().map(this::aTarea).toList()))
                .toList();
        return new RoadmapDetalleDTO(v.getId(), v.getIdEmprendimiento(), nombreEmprendimiento, v.getNumeroVersion(),
                v.isVigente(), v.getFechaGeneracion(), v.getOrigen().name(), v.isDegradado(), mensajeContingencia(v),
                v.getProveedor(), v.getModelo(), avance(SeguimientoRoadmap.avance(v.tareas())), faseActual(v),
                siguienteTarea(v), fases);
    }

    public MisRoadmapsDTO.ResumenDTO aResumen(RoadmapVersion v) {
        return new MisRoadmapsDTO.ResumenDTO(v.getId(), v.getNumeroVersion(), v.getFechaGeneracion(),
                v.getOrigen().name(), v.isDegradado(), avance(SeguimientoRoadmap.avance(v.tareas())), faseActual(v),
                siguienteTarea(v));
    }

    public TareaDTO aTarea(RoadmapTarea t) {
        return new TareaDTO(t.getId(), t.getOrden(), t.getTitulo(), t.getDescripcion(), t.getTipoVerificacion().name(),
                t.getHito() == null ? null : t.getHito().name(),
                t.getHito() == null ? null : t.getHito().getDescripcion(),
                t.getEstado().name(), t.getCompletadaPor() == null ? null : t.getCompletadaPor().name(),
                t.getFechaCompletada(), t.getRetroalimentacion() == null ? null : t.getRetroalimentacion().name());
    }

    public RoadmapDetalleDTO.TareaActualizadaDTO aTareaActualizada(RoadmapTarea t) {
        TareaDTO base = aTarea(t);
        return new RoadmapDetalleDTO.TareaActualizadaDTO(base.id(), base.orden(), base.titulo(), base.descripcion(),
                base.tipoVerificacion(), base.hito(), base.descripcionHito(), base.estado(), base.completadaPor(),
                base.fechaCompletada(), base.retroalimentacion(), t.getFase().getId(),
                avance(SeguimientoRoadmap.avance(t.getFase().getTareas())),
                avance(SeguimientoRoadmap.avance(t.getFase().getVersion().tareas())));
    }

    /**
     * Roadmap de la v1 (tabla roadmaps): cada idea es una tarea MANUAL sin id ni seguimiento. Se muestra
     * para no perderlo; para tener seguimiento hay que regenerarlo
     */
    public RoadmapDetalleDTO desdeHeredado(Roadmap heredado, Integer idEmprendimiento, String nombreEmprendimiento) {
        List<FaseDTO> fases = new ArrayList<>();
        int total = 0;
        int orden = 1;
        for (RoadmapFaseDTO fase : fasesHeredadas(heredado)) {
            List<TareaDTO> tareas = new ArrayList<>();
            int ordenTarea = 1;
            for (String idea : fase.getIdeas() == null ? List.<String>of() : fase.getIdeas()) {
                if (idea == null || idea.isBlank()) {
                    continue;
                }
                tareas.add(new TareaDTO(null, ordenTarea++, idea.trim(), null, "MANUAL", null, null, "PENDIENTE",
                        null, null, null));
            }
            total += tareas.size();
            fases.add(new FaseDTO(null, orden++, fase.getFase(), null, new AvanceDTO(tareas.size(), 0, 0.0), tareas));
        }
        FaseActualDTO actual = fases.stream().filter(f -> !f.tareas().isEmpty()).findFirst()
                .map(f -> new FaseActualDTO(f.orden(), f.nombre())).orElse(null);
        return new RoadmapDetalleDTO(null, idEmprendimiento, nombreEmprendimiento, 0, true,
                heredado.getFechaCreacion() == null ? null : heredado.getFechaCreacion().atZone(ZONA_HEREDADA).toInstant(),
                ORIGEN_HEREDADO, false, null, null, null, new AvanceDTO(total, 0, 0.0), actual, null, fases);
    }

    public MisRoadmapsDTO.ResumenDTO resumenHeredado(Roadmap heredado, Integer idEmprendimiento) {
        RoadmapDetalleDTO detalle = desdeHeredado(heredado, idEmprendimiento, null);
        return new MisRoadmapsDTO.ResumenDTO(null, 0, detalle.fechaGeneracion(), ORIGEN_HEREDADO, false,
                detalle.avance(), detalle.faseActual(), null);
    }

    public static AvanceDTO avance(SeguimientoRoadmap.Avance avance) {
        return new AvanceDTO(avance.totalTareas(), avance.completadas(), avance.porcentaje());
    }

    private static FaseActualDTO faseActual(RoadmapVersion v) {
        return SeguimientoRoadmap.faseActual(v).map(f -> new FaseActualDTO(f.getOrden(), f.getNombre())).orElse(null);
    }

    private static SiguienteTareaDTO siguienteTarea(RoadmapVersion v) {
        return SeguimientoRoadmap.siguienteTarea(v).map(t -> new SiguienteTareaDTO(t.getId(), t.getTitulo())).orElse(null);
    }

    private static String mensajeContingencia(RoadmapVersion v) {
        if (!v.isDegradado()) {
            return null;
        }
        TipoFallaIa motivo;
        try {
            motivo = v.getMotivoDegradacion() == null ? TipoFallaIa.ERROR_INESPERADO : TipoFallaIa.valueOf(v.getMotivoDegradacion());
        } catch (IllegalArgumentException e) {
            motivo = TipoFallaIa.ERROR_INESPERADO;
        }
        return motivo.mensajeContingencia(ModuloIa.ROADMAP);
    }

    private List<RoadmapFaseDTO> fasesHeredadas(Roadmap heredado) {
        if (heredado.getContenido() == null || heredado.getContenido().isBlank()) {
            return List.of();
        }
        try {
            List<RoadmapFaseDTO> fases = objectMapper.readValue(heredado.getContenido(), new TypeReference<>() {
            });
            return fases == null ? List.of() : fases;
        } catch (Exception e) {
            // Nunca se registra el contenido (RNF-17): solo el id
            log.warn("modulo=roadmap operacion=leer_heredado resultado=contenido_invalido roadmapId={}", heredado.getId());
            return List.of();
        }
    }
}
