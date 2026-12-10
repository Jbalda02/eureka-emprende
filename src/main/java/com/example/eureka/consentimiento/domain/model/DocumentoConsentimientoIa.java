package com.example.eureka.consentimiento.domain.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Texto vigente del consentimiento para IA (RF-38). La versión está atada al texto: si el texto, el
 * alcance o los datos que se envían cambian, hay que cambiar {@link #VERSION} y todos los usuarios
 * vuelven a decidir (los consentimientos anteriores pasan a VERSION_ANTERIOR).
 */
public final class DocumentoConsentimientoIa {

    /**
     * 1.1 (Sprint 5): el roadmap y el asistente usan también indicadores del emprendimiento y los mensajes
     * del chat, y el proveedor se elige por configuración. Cambió lo que se envía: hay que volver a decidir.
     * 1.2: el roadmap se basa en los datos del negocio, así que se envía toda su descripción (qué ofrece, a
     * qué público se dirige, qué lo diferencia, historia y propósito), su tipo, categorías, ciudad y año de
     * creación.
     */
    public static final String VERSION = "1.2";
    public static final LocalDate FECHA_PUBLICACION = LocalDate.of(2026, 12, 1);
    public static final List<AlcanceConsentimiento> ALCANCE =
            List.of(AlcanceConsentimiento.ROADMAP, AlcanceConsentimiento.ASISTENTE);

    public static final String TITULO = "Consentimiento para el tratamiento de datos mediante inteligencia artificial";

    public static final List<String> DATOS_QUE_SE_ENVIAN = List.of(
            "Nombre comercial, estado, tipo, categorías, ciudad, año de creación y descripción de tus "
                    + "emprendimientos (qué ofrecen, a qué público se dirigen, qué los diferencia, historia y "
                    + "propósito que registraste)",
            "Atributos de tu perfil de emprendedor: sector, etapa, antigüedad, tamaño de equipo, ciudad de "
                    + "operación y objetivo a corto plazo",
            "Indicadores de tus emprendimientos: visualizaciones, número y promedio de valoraciones, "
                    + "autoevaluaciones y su resultado, avance del roadmap, estado del código QR y cantidad de imágenes",
            "Los mensajes que escribes al asistente y los mensajes recientes de esa conversación");

    public static final List<String> DATOS_QUE_NUNCA_SE_ENVIAN = List.of(
            "Contraseña", "Correo electrónico", "Nombre y apellido", "Número de identificación",
            "Fecha de nacimiento", "Fotografía",
            "Datos de las personas que valoraron tu emprendimiento (solo se envían totales y promedios)");

    public static final String TEXTO = """
            Conecta Emprende usa un proveedor externo de inteligencia artificial (el que configure la \
            institución, por ejemplo Anthropic u OpenAI) para generar el roadmap de tus emprendimientos y las \
            respuestas del asistente conversacional.

            Si aceptas, enviaremos a ese proveedor únicamente, y solo cuando uses esas funciones: el nombre \
            comercial, el estado, el tipo, las categorías, la ciudad, el año de creación y la descripción de tus \
            emprendimientos (qué ofrecen, a qué público se dirigen, qué los diferencia, historia y propósito); los atributos \
            de tu perfil de emprendedor (sector, etapa, antigüedad, tamaño de equipo, ciudad de operación y \
            objetivo a corto plazo); indicadores de tus emprendimientos (visualizaciones, número y promedio de \
            valoraciones, autoevaluaciones y su resultado, avance del roadmap, estado del código QR y cantidad \
            de imágenes); y los mensajes que escribas al asistente con los mensajes recientes de esa conversación.

            Nunca enviaremos tu contraseña, tu correo electrónico, tu nombre y apellido, tu número de \
            identificación, tu fecha de nacimiento ni tu fotografía, ni datos de las personas que valoraron tu \
            emprendimiento: de ellas solo se envían totales y promedios.

            Puedes revocar este consentimiento en cualquier momento desde tu perfil. Desde ese momento no se \
            enviará ningún dato nuevo y las funciones de inteligencia artificial quedarán desactivadas. \
            Revocarlo no borra los roadmaps ni las conversaciones que ya existen.

            Si no aceptas, puedes seguir usando el resto de la plataforma con normalidad.""";

    private DocumentoConsentimientoIa() {
    }
}
