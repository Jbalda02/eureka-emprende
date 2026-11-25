package com.example.eureka.consentimiento.domain.model;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** Funciones de IA que cubre un consentimiento (RNF-16: "alcance") */
public enum AlcanceConsentimiento {

    /** Generación del roadmap del emprendimiento */
    ROADMAP,
    /** Asistente conversacional */
    ASISTENTE;

    /** Forma en que se guarda en la columna "alcance": "ROADMAP,ASISTENTE" */
    public static String serializar(Collection<AlcanceConsentimiento> alcances) {
        return alcances.stream().map(Enum::name).collect(Collectors.joining(","));
    }

    /** Ignora valores vacíos o desconocidos: un alcance que no se reconoce no autoriza nada */
    public static List<AlcanceConsentimiento> leer(String columna) {
        if (columna == null || columna.isBlank()) {
            return List.of();
        }
        return Arrays.stream(columna.split(","))
                .map(String::trim)
                .map(valor -> Arrays.stream(values()).filter(a -> a.name().equals(valor)).findFirst().orElse(null))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }
}
