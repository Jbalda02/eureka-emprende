package com.example.eureka.ia.port.in;

import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.ResultadoIa;
import com.example.eureka.ia.domain.model.SolicitudAsistenteIa;
import com.example.eureka.ia.domain.model.SolicitudRoadmapIa;

/**
 * Único punto por el que el roadmap y el asistente usan la IA. En cada llamada: exige el consentimiento
 * del dueño de los datos (RF-38, RNF-16), llama al proveedor configurado con tiempo límite, cae a la
 * plantilla base si falla (RF-15, RNF-04), deja log (RNF-15) y registra el consumo (RF-33, RNF-05).
 * Nunca lanza una excepción por una falla del proveedor.
 */
public interface ServicioIa {

    /**
     * @param idUsuarioTitular dueño del emprendimiento: su consentimiento es el que se exige
     * @throws com.example.eureka.consentimiento.domain.exception.ConsentimientoRequeridoException 403 sin
     *         consentimiento vigente para ROADMAP; no se contacta al proveedor
     */
    ResultadoIa<PlanRoadmapIa> generarRoadmap(Integer idUsuarioTitular, SolicitudRoadmapIa solicitud);

    /**
     * @param idEmprendimiento emprendimiento en foco, o null
     * @throws com.example.eureka.consentimiento.domain.exception.ConsentimientoRequeridoException 403 sin
     *         consentimiento vigente para ASISTENTE; no se contacta al proveedor
     */
    ResultadoIa<String> responderAsistente(Integer idUsuario, Integer idEmprendimiento, SolicitudAsistenteIa solicitud);
}
