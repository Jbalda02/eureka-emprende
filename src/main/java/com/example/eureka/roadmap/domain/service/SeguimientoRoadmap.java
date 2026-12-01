package com.example.eureka.roadmap.domain.service;

import com.example.eureka.ia.domain.model.AvanceRoadmapIa;
import com.example.eureka.ia.domain.model.ContextoEmprendimientoIa;
import com.example.eureka.roadmap.domain.model.CompletadaPor;
import com.example.eureka.roadmap.domain.model.RoadmapFase;
import com.example.eureka.roadmap.domain.model.RoadmapTarea;
import com.example.eureka.roadmap.domain.model.RoadmapVersion;
import com.example.eureka.roadmap.domain.model.TipoVerificacion;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Seguimiento automático del avance (T5.5, RF-13): cierra las tareas HITO cuyo hito se cumple y calcula
 * el avance, la fase actual y la siguiente tarea. Una tarea completada no se reabre sola.
 */
public final class SeguimientoRoadmap {

    /** Tareas pendientes que se informan al asistente */
    static final int PROXIMAS_TAREAS = 3;

    private SeguimientoRoadmap() {
    }

    public record Avance(int totalTareas, int completadas, double porcentaje) {
    }

    /** @return las tareas que se acaban de cerrar (para guardarlas) */
    public static List<RoadmapTarea> aplicarHitos(RoadmapVersion version, ContextoEmprendimientoIa contexto, Instant ahora) {
        List<RoadmapTarea> cerradas = new ArrayList<>();
        for (RoadmapTarea tarea : version.tareas()) {
            if (cumpleHito(tarea, contexto) && !tarea.completada()) {
                tarea.completar(CompletadaPor.SISTEMA, ahora);
                cerradas.add(tarea);
            }
        }
        return cerradas;
    }

    public static Avance avance(Collection<RoadmapTarea> tareas) {
        return avance(tareas, RoadmapTarea::completada);
    }

    /** Primera fase con tareas pendientes; vacía si todo está completado */
    public static Optional<RoadmapFase> faseActual(RoadmapVersion version) {
        return faseActual(version, RoadmapTarea::completada);
    }

    /** Primera tarea pendiente de la fase actual */
    public static Optional<RoadmapTarea> siguienteTarea(RoadmapVersion version) {
        return faseActual(version).flatMap(f -> f.getTareas().stream().filter(t -> !t.completada()).findFirst());
    }

    /**
     * Avance para el asistente (RF-19) sin modificar nada: cuenta como completadas las tareas HITO cuyo hito
     * ya se cumple aunque aún no se hayan guardado así
     */
    public static AvanceRoadmapIa paraIa(RoadmapVersion version, ContextoEmprendimientoIa contexto) {
        Predicate<RoadmapTarea> hecha = t -> t.completada() || cumpleHito(t, contexto);
        Avance avance = avance(version.tareas(), hecha);
        String fase = faseActual(version, hecha).map(RoadmapFase::getNombre).orElse(null);
        List<String> proximas = version.tareas().stream().filter(hecha.negate())
                .limit(PROXIMAS_TAREAS).map(RoadmapTarea::getTitulo).toList();
        return new AvanceRoadmapIa(avance.totalTareas(), avance.completadas(), avance.porcentaje(), fase, proximas);
    }

    private static boolean cumpleHito(RoadmapTarea tarea, ContextoEmprendimientoIa contexto) {
        return tarea.getTipoVerificacion() == TipoVerificacion.HITO && tarea.getHito() != null && contexto != null
                && tarea.getHito().alcanzado(contexto);
    }

    private static Avance avance(Collection<RoadmapTarea> tareas, Predicate<RoadmapTarea> hecha) {
        int total = tareas.size();
        int completadas = (int) tareas.stream().filter(hecha).count();
        double porcentaje = total == 0 ? 0.0 : Math.round(completadas * 1000.0 / total) / 10.0;
        return new Avance(total, completadas, porcentaje);
    }

    private static Optional<RoadmapFase> faseActual(RoadmapVersion version, Predicate<RoadmapTarea> hecha) {
        return version.getFases().stream()
                .filter(f -> f.getTareas().stream().anyMatch(hecha.negate()))
                .findFirst();
    }
}
