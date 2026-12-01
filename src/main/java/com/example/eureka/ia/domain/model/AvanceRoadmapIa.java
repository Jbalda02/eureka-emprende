package com.example.eureka.ia.domain.model;

import java.util.List;

/** Avance del roadmap vigente que el asistente puede comentar (RF-19) */
public record AvanceRoadmapIa(int totalTareas, int completadas, double porcentaje, String faseActual,
                              List<String> proximasTareas) {
}
