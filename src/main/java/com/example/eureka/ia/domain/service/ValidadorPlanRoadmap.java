package com.example.eureka.ia.domain.service;

import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.ProveedorIaException;
import com.example.eureka.ia.domain.model.TipoFallaIa;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Limpia el roadmap que devuelve un proveedor antes de guardarlo: descarta fases y tareas vacías, recorta
 * textos al largo de las columnas, limita cantidades y deja sin hito (tarea MANUAL) cualquier código que
 * no sea un hito conocido. Si no queda ninguna fase útil, la respuesta es inválida y se degrada (RF-15).
 */
public final class ValidadorPlanRoadmap {

    public static final int LARGO_NOMBRE_FASE = 100;
    public static final int LARGO_OBJETIVO_FASE = 500;
    public static final int LARGO_TITULO_TAREA = 200;
    public static final int LARGO_DESCRIPCION_TAREA = 1000;

    private ValidadorPlanRoadmap() {
    }

    /**
     * @param hitosValidos códigos de hito aceptados
     * @return el plan limpio; las tareas sin hito válido llevan {@code hito = null}
     * @throws ProveedorIaException RESPUESTA_INVALIDA si no queda ninguna fase con tareas
     */
    public static PlanRoadmapIa sanear(PlanRoadmapIa plan, Set<String> hitosValidos) {
        List<PlanRoadmapIa.Fase> fases = new ArrayList<>();
        if (plan != null && plan.fases() != null) {
            for (PlanRoadmapIa.Fase fase : plan.fases()) {
                if (fases.size() == PromptsIa.MAX_FASES) {
                    break;
                }
                PlanRoadmapIa.Fase limpia = sanear(fase, hitosValidos);
                if (limpia != null) {
                    fases.add(limpia);
                }
            }
        }
        if (fases.isEmpty()) {
            throw new ProveedorIaException(TipoFallaIa.RESPUESTA_INVALIDA, false, "El roadmap no trae fases con tareas");
        }
        return new PlanRoadmapIa(fases);
    }

    private static PlanRoadmapIa.Fase sanear(PlanRoadmapIa.Fase fase, Set<String> hitosValidos) {
        if (fase == null || vacio(fase.nombre()) || fase.tareas() == null) {
            return null;
        }
        List<PlanRoadmapIa.Tarea> tareas = new ArrayList<>();
        for (PlanRoadmapIa.Tarea tarea : fase.tareas()) {
            if (tareas.size() == PromptsIa.MAX_TAREAS_POR_FASE) {
                break;
            }
            if (tarea == null || vacio(tarea.titulo())) {
                continue;
            }
            String hito = tarea.hito() == null ? null : tarea.hito().trim().toUpperCase();
            tareas.add(new PlanRoadmapIa.Tarea(recortar(tarea.titulo(), LARGO_TITULO_TAREA),
                    vacio(tarea.descripcion()) ? null : recortar(tarea.descripcion(), LARGO_DESCRIPCION_TAREA),
                    hito != null && hitosValidos.contains(hito) ? hito : null));
        }
        if (tareas.isEmpty()) {
            return null;
        }
        return new PlanRoadmapIa.Fase(recortar(fase.nombre(), LARGO_NOMBRE_FASE),
                vacio(fase.objetivo()) ? null : recortar(fase.objetivo(), LARGO_OBJETIVO_FASE), tareas);
    }

    private static boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }

    private static String recortar(String texto, int largo) {
        String limpio = texto.trim();
        return limpio.length() <= largo ? limpio : limpio.substring(0, largo);
    }
}
