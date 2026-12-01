package com.example.eureka.ia.infrastructure.adapter;

import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.RespuestaProveedorIa;
import com.example.eureka.ia.domain.model.SolicitudAsistenteIa;
import com.example.eureka.ia.domain.model.SolicitudRoadmapIa;
import com.example.eureka.ia.domain.service.PlantillaAsistenteIa;
import com.example.eureka.ia.domain.service.PlantillaRoadmapIa;
import com.example.eureka.ia.port.out.ProveedorIa;

/**
 * Adaptador sin red (T5.2, RF-15, RNF-04): roadmap base y respuestas básicas armadas con los datos del
 * emprendedor. Es el proveedor por defecto sin clave (AI_PROVIDER=plantilla) y el respaldo cuando el
 * proveedor externo falla. No envía datos fuera del servidor y no falla.
 */
public class PlantillaProveedorIa implements ProveedorIa {

    public static final String NOMBRE = "plantilla";
    public static final String MODELO = "plantilla-base-v1";

    @Override
    public String nombre() {
        return NOMBRE;
    }

    @Override
    public String modelo() {
        return MODELO;
    }

    @Override
    public boolean esExterno() {
        return false;
    }

    @Override
    public RespuestaProveedorIa<PlanRoadmapIa> generarRoadmap(SolicitudRoadmapIa solicitud) {
        return RespuestaProveedorIa.sinConsumo(PlantillaRoadmapIa.generar(solicitud), MODELO);
    }

    @Override
    public RespuestaProveedorIa<String> responderAsistente(SolicitudAsistenteIa solicitud) {
        return RespuestaProveedorIa.sinConsumo(PlantillaAsistenteIa.responder(solicitud), MODELO);
    }
}
