package com.example.eureka.ia.domain.service;

import com.example.eureka.ia.domain.model.HitoIa;
import com.example.eureka.ia.domain.model.PlanRoadmapIa;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Esquema JSON de la salida estructurada del roadmap ({@link PlanRoadmapIa}). Lo usan el adaptador de
 * Anthropic (output_config.format) y el de OpenAI (response_format json_schema): ningún adaptador parsea
 * texto libre. Todos los campos son obligatorios y sin propiedades adicionales (modo estricto).
 */
public final class EsquemaRoadmapIa {

    public static final String NOMBRE = "roadmap_emprendimiento";

    private EsquemaRoadmapIa() {
    }

    public static Map<String, Object> esquema(List<HitoIa> hitos) {
        List<String> codigos = new ArrayList<>();
        hitos.forEach(h -> codigos.add(h.codigo()));
        codigos.add(PlanRoadmapIa.SIN_HITO);

        Map<String, Object> tarea = objeto(
                "titulo", texto("Tarea breve y accionable, en infinitivo"),
                "descripcion", texto("Cómo hacerla, en una o dos frases"),
                "hito", Map.of("type", "string", "enum", codigos,
                        "description", "Código del hito verificable que la cierra, o " + PlanRoadmapIa.SIN_HITO));
        Map<String, Object> fase = objeto(
                "nombre", texto("Nombre corto de la fase"),
                "objetivo", texto("Qué se logra al terminar la fase"),
                "tareas", Map.of("type", "array", "items", tarea));
        return objeto("fases", Map.of("type", "array", "items", fase));
    }

    private static Map<String, Object> texto(String descripcion) {
        return Map.of("type", "string", "description", descripcion);
    }

    /** Objeto con las propiedades en orden, todas obligatorias y sin adicionales */
    private static Map<String, Object> objeto(Object... nombresYEsquemas) {
        Map<String, Object> propiedades = new LinkedHashMap<>();
        for (int i = 0; i < nombresYEsquemas.length; i += 2) {
            propiedades.put((String) nombresYEsquemas[i], nombresYEsquemas[i + 1]);
        }
        Map<String, Object> objeto = new LinkedHashMap<>();
        objeto.put("type", "object");
        objeto.put("properties", propiedades);
        objeto.put("required", List.copyOf(propiedades.keySet()));
        objeto.put("additionalProperties", false);
        return objeto;
    }
}
