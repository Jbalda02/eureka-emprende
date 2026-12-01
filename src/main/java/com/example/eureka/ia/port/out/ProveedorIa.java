package com.example.eureka.ia.port.out;

import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.RespuestaProveedorIa;
import com.example.eureka.ia.domain.model.SolicitudAsistenteIa;
import com.example.eureka.ia.domain.model.SolicitudRoadmapIa;

/**
 * Puerto del proveedor de IA (RF-32, RNF-19). Hay un adaptador por proveedor (Anthropic, OpenAI y la
 * plantilla local) y se elige por configuración (AI_PROVIDER): el roadmap y el asistente no conocen al
 * proveedor. Los adaptadores no controlan el consentimiento ni el tiempo límite: lo hace
 * {@link com.example.eureka.ia.port.in.ServicioIa}, que es el único que los llama.
 */
public interface ProveedorIa {

    /** Nombre para logs y consumos: anthropic, openai o plantilla */
    String nombre();

    /** Modelo configurado */
    String modelo();

    /** true si envía datos fuera del servidor (exige consentimiento, puede fallar) */
    boolean esExterno();

    /**
     * @throws com.example.eureka.ia.domain.model.ProveedorIaException con la falla ya clasificada
     */
    RespuestaProveedorIa<PlanRoadmapIa> generarRoadmap(SolicitudRoadmapIa solicitud);

    /**
     * @throws com.example.eureka.ia.domain.model.ProveedorIaException con la falla ya clasificada
     */
    RespuestaProveedorIa<String> responderAsistente(SolicitudAsistenteIa solicitud);
}
