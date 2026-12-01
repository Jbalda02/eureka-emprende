package com.example.eureka.roadmap.domain.service;

import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.ResultadoIa;
import com.example.eureka.ia.domain.model.SolicitudRoadmapIa;
import com.example.eureka.roadmap.domain.model.EstadoTarea;
import com.example.eureka.roadmap.domain.model.HitoRoadmap;
import com.example.eureka.roadmap.domain.model.RoadmapFase;
import com.example.eureka.roadmap.domain.model.RoadmapTarea;
import com.example.eureka.roadmap.domain.model.RoadmapVersion;
import com.example.eureka.roadmap.domain.model.TipoVerificacion;

import java.time.Instant;
import java.util.Optional;

/**
 * Convierte el roadmap que devolvió la IA (o la plantilla) en una versión persistible (T5.4) y clasifica
 * cada tarea (T5.5): con un hito conocido es HITO; sin hito o con uno desconocido, MANUAL.
 */
public final class ConstructorRoadmap {

    private ConstructorRoadmap() {
    }

    public static RoadmapVersion construir(ResultadoIa<PlanRoadmapIa> resultado, Integer idEmprendimiento,
                                           int numeroVersion, Integer idUsuarioSolicitante, Instant ahora) {
        RoadmapVersion version = new RoadmapVersion();
        version.setIdEmprendimiento(idEmprendimiento);
        version.setNumeroVersion(numeroVersion);
        version.setVigente(true);
        version.setOrigen(resultado.origen());
        version.setDegradado(resultado.degradado());
        version.setMotivoDegradacion(resultado.motivo() == null ? null : resultado.motivo().name());
        version.setProveedor(resultado.proveedor());
        version.setModelo(resultado.modelo());
        version.setFuentes(SolicitudRoadmapIa.FUENTES);
        version.setIdUsuarioSolicitante(idUsuarioSolicitante);
        version.setFechaGeneracion(ahora);

        int ordenFase = 1;
        for (PlanRoadmapIa.Fase faseIa : resultado.contenido().fases()) {
            RoadmapFase fase = new RoadmapFase();
            fase.setOrden(ordenFase++);
            fase.setNombre(faseIa.nombre());
            fase.setObjetivo(faseIa.objetivo());
            int ordenTarea = 1;
            for (PlanRoadmapIa.Tarea tareaIa : faseIa.tareas()) {
                RoadmapTarea tarea = new RoadmapTarea();
                tarea.setOrden(ordenTarea++);
                tarea.setTitulo(tareaIa.titulo());
                tarea.setDescripcion(tareaIa.descripcion());
                Optional<HitoRoadmap> hito = HitoRoadmap.desde(tareaIa.hito());
                tarea.setTipoVerificacion(hito.isPresent() ? TipoVerificacion.HITO : TipoVerificacion.MANUAL);
                tarea.setHito(hito.orElse(null));
                tarea.setEstado(EstadoTarea.PENDIENTE);
                fase.agregarTarea(tarea);
            }
            version.agregarFase(fase);
        }
        return version;
    }
}
