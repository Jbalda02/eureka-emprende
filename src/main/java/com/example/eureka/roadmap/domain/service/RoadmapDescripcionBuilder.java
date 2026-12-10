package com.example.eureka.roadmap.domain.service;

import com.example.eureka.entrepreneurship.domain.model.DescripcionEmprendimiento;

import java.util.List;

public class RoadmapDescripcionBuilder {

    public static final int DESC_OFERTA = 1;
    public static final int DESC_HISTORIA = 2;
    public static final int DESC_DIFERENCIADOR = 3;
    public static final int DESC_PUBLICO_OBJETIVO = 4;
    public static final int DESC_PROPOSITO = 5;

    /** Une las respuestas de una pregunta de descripción (tabla descripciones); "" si no hay */
    public String construir(List<DescripcionEmprendimiento> descripciones, int idPregunta) {
        StringBuilder texto = new StringBuilder();
        for (DescripcionEmprendimiento e : descripciones) {
            if (e.getDescripciones() == null || e.getDescripciones().getId() == null
                    || e.getRespuesta() == null || e.getRespuesta().isBlank()
                    || e.getDescripciones().getId() != idPregunta) {
                continue;
            }
            texto.append(' ').append(e.getRespuesta().trim());
        }
        return texto.toString().trim();
    }

    public String construirHistoria(List<DescripcionEmprendimiento> descripciones) {
        String historia = "";
        for (DescripcionEmprendimiento e : descripciones) {
            if (e.getDescripciones() == null ||
                    e.getDescripciones().getId() == null ||
                    e.getRespuesta() == null ||
                    e.getRespuesta().isBlank()) {
                continue;
            }
            if (e.getDescripciones().getId() == DESC_HISTORIA) {
                historia = (historia + " " + e.getRespuesta()).trim();
            }
        }
        return historia;
    }

    public String construirObjetivo(List<DescripcionEmprendimiento> descripciones) {
        String objetivo = "";
        for (DescripcionEmprendimiento e : descripciones) {
            if (e.getDescripciones() == null ||
                    e.getDescripciones().getId() == null ||
                    e.getRespuesta() == null ||
                    e.getRespuesta().isBlank()) {
                continue;
            }
            if (e.getDescripciones().getId() == DESC_PROPOSITO) {
                objetivo = (objetivo + " " + e.getRespuesta()).trim();
            }
        }
        return objetivo;
    }
}
