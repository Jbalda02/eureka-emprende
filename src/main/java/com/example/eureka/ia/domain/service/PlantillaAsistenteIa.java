package com.example.eureka.ia.domain.service;

import com.example.eureka.ia.domain.model.AvanceRoadmapIa;
import com.example.eureka.ia.domain.model.ContextoEmprendimientoIa;
import com.example.eureka.ia.domain.model.IndicadoresIa;
import com.example.eureka.ia.domain.model.SolicitudAsistenteIa;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * Respuestas básicas del asistente sin red (RF-15, RNF-04): reconoce la intención por palabras clave y
 * responde con los datos reales del emprendedor (RF-19). Determinista.
 */
public final class PlantillaAsistenteIa {

    private static final Locale ES = Locale.forLanguageTag("es-EC");

    enum Intencion { VISUALIZACIONES, VALORACIONES, AUTOEVALUACION, SIGUIENTE_PASO, ESTADO, GENERAL }

    private PlantillaAsistenteIa() {
    }

    public static String responder(SolicitudAsistenteIa solicitud) {
        List<ContextoEmprendimientoIa> emprendimientos = solicitud.contexto().considerados();
        if (emprendimientos.isEmpty()) {
            return "Aún no tienes emprendimientos registrados. Crea el primero desde \"Mis emprendimientos\" "
                    + "y podré contarte cómo van sus visualizaciones, valoraciones y su roadmap.";
        }
        Intencion intencion = intencion(solicitud.pregunta());
        StringBuilder texto = new StringBuilder();
        for (ContextoEmprendimientoIa e : emprendimientos) {
            if (!texto.isEmpty()) {
                texto.append('\n');
            }
            texto.append(switch (intencion) {
                case VISUALIZACIONES -> visualizaciones(e);
                case VALORACIONES -> valoraciones(e);
                case AUTOEVALUACION -> autoevaluacion(e);
                case SIGUIENTE_PASO -> siguientePaso(e);
                case ESTADO -> estado(e);
                case GENERAL -> visualizaciones(e) + " " + valoraciones(e) + " " + siguientePaso(e);
            });
        }
        if (intencion == Intencion.GENERAL) {
            texto.append("\nPuedes preguntarme por tus visualizaciones, valoraciones, autoevaluación o tu siguiente paso.");
        }
        return texto.toString();
    }

    static Intencion intencion(String pregunta) {
        String p = normalizar(pregunta);
        if (contiene(p, "visualiz", "vista", "visita")) {
            return Intencion.VISUALIZACIONES;
        }
        if (contiene(p, "valorac", "calific", "estrella", "opinion", "resena", "clientes dicen")) {
            return Intencion.VALORACIONES;
        }
        if (contiene(p, "autoevalu", "brecha", "mejorar", "diagnost")) {
            return Intencion.AUTOEVALUACION;
        }
        if (contiene(p, "siguiente", "paso", "roadmap", "avance", "tarea", "que hago", "que debo")) {
            return Intencion.SIGUIENTE_PASO;
        }
        if (contiene(p, "estado", "publicad", "aprobac", "borrador")) {
            return Intencion.ESTADO;
        }
        return Intencion.GENERAL;
    }

    private static String visualizaciones(ContextoEmprendimientoIa e) {
        long vistas = e.indicadores().visualizaciones();
        String base = nombre(e) + " lleva " + vistas + (vistas == 1 ? " visualización." : " visualizaciones.");
        return vistas < 50 ? base + " Compartir su enlace y su QR ayuda a sumar visitas." : base;
    }

    private static String valoraciones(ContextoEmprendimientoIa e) {
        IndicadoresIa i = e.indicadores();
        if (i.valoraciones() == 0) {
            return nombre(e) + " aún no tiene valoraciones. Activa tu QR y pide a tus clientes que te valoren.";
        }
        String promedio = i.promedioEstrellas() == null ? ""
                : ", con un promedio de " + String.format(ES, "%.1f", i.promedioEstrellas()) + " de 5 estrellas";
        return nombre(e) + " tiene " + i.valoraciones() + (i.valoraciones() == 1 ? " valoración" : " valoraciones")
                + promedio + ".";
    }

    private static String autoevaluacion(ContextoEmprendimientoIa e) {
        if (e.indicadores().autoevaluaciones() == 0) {
            return nombre(e) + " aún no tiene autoevaluaciones. Respóndela para conocer tu etapa y tus brechas.";
        }
        StringBuilder texto = new StringBuilder(nombre(e)).append(" tiene ")
                .append(e.indicadores().autoevaluaciones()).append(" autoevaluación(es)");
        if (e.etapaDiagnosticada() != null) {
            texto.append("; la última lo ubica en la etapa ").append(e.etapaDiagnosticada());
        }
        texto.append('.');
        if (!e.brechas().isEmpty()) {
            texto.append(" Conviene trabajar primero en: ").append(String.join(", ", e.brechas())).append('.');
        }
        return texto.toString();
    }

    private static String siguientePaso(ContextoEmprendimientoIa e) {
        AvanceRoadmapIa avance = e.avanceRoadmap();
        if (avance == null) {
            return nombre(e) + " aún no tiene roadmap. Genéralo desde la sección Roadmap para ver tus próximos pasos.";
        }
        StringBuilder texto = new StringBuilder("El roadmap de ").append(nombre(e)).append(" va en ")
                .append(String.format(ES, "%.1f", avance.porcentaje())).append(" % (")
                .append(avance.completadas()).append(" de ").append(avance.totalTareas()).append(" tareas).");
        if (avance.proximasTareas().isEmpty()) {
            texto.append(" ¡Completaste todas las tareas!");
        } else {
            texto.append(" Tu siguiente paso: ").append(avance.proximasTareas().get(0)).append('.');
        }
        return texto.toString();
    }

    private static String estado(ContextoEmprendimientoIa e) {
        String estado = e.estado() == null ? "sin estado" : e.estado().toLowerCase(ES).replace('_', ' ');
        return nombre(e) + " está en estado " + estado + (e.publicado() ? "." : "; publícalo para recibir visitas y valoraciones.");
    }

    private static String nombre(ContextoEmprendimientoIa e) {
        return e.nombreComercial() == null || e.nombreComercial().isBlank() ? "Tu emprendimiento" : e.nombreComercial().trim();
    }

    private static boolean contiene(String texto, String... claves) {
        for (String clave : claves) {
            if (texto.contains(clave)) {
                return true;
            }
        }
        return false;
    }

    private static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(ES);
    }
}
