package com.example.eureka.ia.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * Roadmap estructurado que devuelve un proveedor (salida estructurada con el esquema de
 * {@link com.example.eureka.ia.domain.service.EsquemaRoadmapIa}).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PlanRoadmapIa(List<Fase> fases) {

    /** Valor del campo hito cuando la tarea no se verifica con datos del sistema */
    public static final String SIN_HITO = "NINGUNO";

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Fase(String nombre, String objetivo, List<Tarea> tareas) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Tarea(String titulo, String descripcion, String hito) {
    }
}
