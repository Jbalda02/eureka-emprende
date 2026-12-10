package com.example.eureka.ia.domain.model;

import java.util.List;

/**
 * Lo único que el sistema sabe de un emprendimiento al pedir algo a la IA (T5.3, RF-12). Está armado
 * siempre a partir de datos persistidos (RNF-05) y solo con campos consentidos (RNF-17).
 *
 * @param etapaDiagnosticada etapa de la última autoevaluación (RF-08), o null
 * @param brechas            dimensiones débiles de la última autoevaluación, o lista vacía
 * @param avanceRoadmap      avance del roadmap vigente, o null si no tiene
 * @param negocio            qué ofrece, a quién, qué lo diferencia, tipo, categorías, ciudad y año
 */
public record ContextoEmprendimientoIa(Integer idEmprendimiento, String nombreComercial, String estado,
                                       String historia, String objetivo, PerfilIa perfil,
                                       IndicadoresIa indicadores, String etapaDiagnosticada,
                                       List<String> brechas, AvanceRoadmapIa avanceRoadmap, NegocioIa negocio) {

    public static final String ESTADO_PUBLICADO = "PUBLICADO";

    public ContextoEmprendimientoIa {
        perfil = perfil == null ? PerfilIa.VACIO : perfil;
        indicadores = indicadores == null ? IndicadoresIa.VACIOS : indicadores;
        brechas = brechas == null ? List.of() : List.copyOf(brechas);
        negocio = negocio == null ? NegocioIa.VACIO : negocio;
    }

    /** Sin datos del negocio (pruebas y usos que no los necesitan) */
    public ContextoEmprendimientoIa(Integer idEmprendimiento, String nombreComercial, String estado,
                                    String historia, String objetivo, PerfilIa perfil,
                                    IndicadoresIa indicadores, String etapaDiagnosticada,
                                    List<String> brechas, AvanceRoadmapIa avanceRoadmap) {
        this(idEmprendimiento, nombreComercial, estado, historia, objetivo, perfil, indicadores,
                etapaDiagnosticada, brechas, avanceRoadmap, NegocioIa.VACIO);
    }

    public boolean publicado() {
        return ESTADO_PUBLICADO.equalsIgnoreCase(estado);
    }

    public boolean descripcionCompleta() {
        return historia != null && !historia.isBlank() && objetivo != null && !objetivo.isBlank();
    }

    public ContextoEmprendimientoIa conAvance(AvanceRoadmapIa avance) {
        return new ContextoEmprendimientoIa(idEmprendimiento, nombreComercial, estado, historia, objetivo, perfil,
                indicadores, etapaDiagnosticada, brechas, avance, negocio);
    }
}
