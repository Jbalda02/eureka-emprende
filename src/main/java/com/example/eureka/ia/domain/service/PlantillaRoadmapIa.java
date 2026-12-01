package com.example.eureka.ia.domain.service;

import com.example.eureka.ia.domain.model.ContextoEmprendimientoIa;
import com.example.eureka.ia.domain.model.IndicadoresIa;
import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.SolicitudRoadmapIa;

import java.util.ArrayList;
import java.util.List;

/**
 * Roadmap base determinista (RF-15, RNF-04): se arma sin red a partir del perfil y los indicadores. Es el
 * que se usa con AI_PROVIDER=plantilla y cuando el proveedor falla. Las mismas entradas dan siempre el
 * mismo roadmap. Los códigos de hito coinciden con {@code HitoRoadmap}.
 */
public final class PlantillaRoadmapIa {

    private PlantillaRoadmapIa() {
    }

    public static PlanRoadmapIa generar(SolicitudRoadmapIa solicitud) {
        ContextoEmprendimientoIa c = solicitud.contexto();
        IndicadoresIa i = c.indicadores();
        String nombre = c.nombreComercial() == null || c.nombreComercial().isBlank()
                ? "tu emprendimiento" : c.nombreComercial().trim();
        String sector = c.perfil().sector() == null ? "" : " en el sector " + c.perfil().sector();

        List<PlanRoadmapIa.Fase> fases = new ArrayList<>();
        fases.add(new PlanRoadmapIa.Fase("Idea y propuesta de valor",
                "Aclarar qué ofreces, a quién y por qué te eligen", List.of(
                tarea("Completar el perfil de emprendedor",
                        "Registra sector, etapa, objetivo, fecha de inicio, tamaño del equipo y ciudad para recibir "
                                + "recomendaciones más precisas.", "PERFIL_COMPLETO"),
                tarea("Escribir la historia y el objetivo del emprendimiento",
                        "Cuenta cómo nació " + nombre + " y qué quieres lograr; es lo primero que leen los visitantes.",
                        "DESCRIPCION_COMPLETA"),
                tarea("Definir el cliente ideal",
                        "Describe en una frase a quién le vendes" + sector + " y qué problema le resuelves.", null))));

        fases.add(new PlanRoadmapIa.Fase("Presencia y validación",
                "Mostrar el emprendimiento en la plataforma y abrirlo a valoraciones", List.of(
                tarea("Cargar imágenes del emprendimiento",
                        "Sube fotos de tus productos o servicios; ayudan a que los visitantes confíen en ti.",
                        "MULTIMEDIA_CARGADA"),
                tarea("Cargar tu foto de perfil", "Una foto tuya hace más cercano tu perfil público.", "FOTO_PERFIL"),
                tarea("Publicar el emprendimiento", c.publicado()
                                ? "Mantén actualizados los datos de " + nombre + "."
                                : "Completa los datos de " + nombre + " y envíalo a aprobación para que sea visible.",
                        "EMPRENDIMIENTO_PUBLICADO"),
                tarea("Activar el código QR de valoración",
                        "Genera el QR e imprímelo para que tus clientes te valoren desde el celular.", "QR_ACTIVO"))));

        fases.add(new PlanRoadmapIa.Fase("Primeras valoraciones",
                "Conocer la opinión de los clientes y diagnosticar el emprendimiento", List.of(
                tarea("Conseguir la primera valoración",
                        "Pide a un cliente de confianza que escanee tu QR y deje su valoración.", "PRIMERA_VALORACION"),
                tarea("Realizar la autoevaluación",
                        "Responde la autoevaluación para conocer tu etapa y tus principales brechas.",
                        "AUTOEVALUACION_REALIZADA"),
                tarea("Llegar a 5 valoraciones",
                        "Llevas " + i.valoraciones() + " valoraciones; con 5 ya tienes una tendencia confiable.",
                        "VALORACIONES_5"))));

        List<PlanRoadmapIa.Tarea> mejora = new ArrayList<>();
        if (c.brechas().isEmpty()) {
            mejora.add(tarea("Revisar lo que dicen tus clientes",
                    "Lee tus valoraciones y elige un aspecto concreto para mejorar este mes.", null));
        } else {
            mejora.add(tarea("Trabajar la brecha principal: " + c.brechas().get(0),
                    "Define una acción concreta para mejorar en " + c.brechas().get(0)
                            + " y mídela en tus próximas valoraciones.", null));
        }
        mejora.add(tarea("Alcanzar un promedio de 4 estrellas",
                i.promedioEstrellas() == null
                        ? "Cuando recibas valoraciones, apunta a un promedio de 4 estrellas o más."
                        : "Tu promedio actual es " + String.format(java.util.Locale.forLanguageTag("es-EC"), "%.1f",
                        i.promedioEstrellas()) + " estrellas; apunta a 4 o más.",
                "PROMEDIO_4"));
        fases.add(new PlanRoadmapIa.Fase("Mejora continua", "Convertir la retroalimentación en mejoras", mejora));

        List<PlanRoadmapIa.Tarea> crecimiento = new ArrayList<>();
        crecimiento.add(tarea("Llegar a 50 visualizaciones",
                "Llevas " + i.visualizaciones() + " visualizaciones; comparte el enlace de tu emprendimiento para atraer visitas.",
                "VISUALIZACIONES_50"));
        crecimiento.add(tarea("Difundir el emprendimiento en redes sociales",
                "Publica en tus redes el enlace de " + nombre + " con una foto y una oferta clara.", null));
        if (c.perfil().objetivo() != null) {
            crecimiento.add(tarea("Plan para tu objetivo: " + c.perfil().objetivo(),
                    "Escribe tres acciones con fecha para avanzar hacia ese objetivo.", null));
        }
        fases.add(new PlanRoadmapIa.Fase("Crecimiento", "Ganar visibilidad y avanzar hacia tu objetivo", crecimiento));
        return new PlanRoadmapIa(fases);
    }

    private static PlanRoadmapIa.Tarea tarea(String titulo, String descripcion, String hito) {
        return new PlanRoadmapIa.Tarea(titulo, descripcion, hito);
    }
}
