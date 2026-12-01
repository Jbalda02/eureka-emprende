package com.example.eureka.ia.domain.model;

import java.util.List;

/**
 * Pedido de un roadmap al proveedor.
 *
 * @param hitos hitos verificables que puede asignar a las tareas
 */
public record SolicitudRoadmapIa(ContextoEmprendimientoIa contexto, List<HitoIa> hitos) {

    /** Fuentes de datos que alimentan el roadmap (RNF-05) */
    public static final String FUENTES = "perfil_emprendedor,descripcion_emprendimiento,metricas_generales,"
            + "valoraciones,autoevaluaciones,emprendimiento_qr,multimedia";

    public SolicitudRoadmapIa {
        hitos = hitos == null ? List.of() : List.copyOf(hitos);
    }
}
