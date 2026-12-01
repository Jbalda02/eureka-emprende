package com.example.eureka.ia.domain.model;

import java.util.List;

/**
 * Pedido de una respuesta del asistente.
 *
 * @param historial turnos previos de la misma conversación, del más antiguo al más reciente
 * @param pregunta  mensaje nuevo del emprendedor
 */
public record SolicitudAsistenteIa(ContextoUsuarioIa contexto, List<MensajeIa> historial, String pregunta) {

    public SolicitudAsistenteIa {
        historial = historial == null ? List.of() : List.copyOf(historial);
    }
}
