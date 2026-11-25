package com.example.eureka.consentimiento.domain.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Texto vigente del consentimiento para IA (RF-38). La versión está atada al texto: si el texto, el
 * alcance o los datos que se envían cambian, hay que cambiar {@link #VERSION} y todos los usuarios
 * vuelven a decidir (los consentimientos anteriores pasan a VERSION_ANTERIOR).
 */
public final class DocumentoConsentimientoIa {

    public static final String VERSION = "1.0";
    public static final LocalDate FECHA_PUBLICACION = LocalDate.of(2026, 11, 24);
    public static final List<AlcanceConsentimiento> ALCANCE =
            List.of(AlcanceConsentimiento.ROADMAP, AlcanceConsentimiento.ASISTENTE);

    public static final String TITULO = "Consentimiento para el tratamiento de datos mediante inteligencia artificial";

    public static final List<String> DATOS_QUE_SE_ENVIAN = List.of(
            "Descripción de tu emprendimiento (historia y objetivos que registraste)",
            "Atributos de tu perfil de emprendedor: sector, etapa, antigüedad, tamaño de equipo, ciudad de "
                    + "operación y objetivo a corto plazo");

    public static final List<String> DATOS_QUE_NUNCA_SE_ENVIAN = List.of(
            "Contraseña", "Correo electrónico", "Número de identificación", "Fecha de nacimiento", "Fotografía");

    public static final String TEXTO = """
            Conecta Emprende usa un proveedor externo de inteligencia artificial (actualmente OpenAI) para \
            generar el roadmap de tu emprendimiento y, cuando esté disponible, las respuestas del asistente \
            conversacional.

            Si aceptas, enviaremos a ese proveedor únicamente la descripción de tu emprendimiento (la historia \
            y los objetivos que registraste) y los atributos de tu perfil de emprendedor (sector, etapa, \
            antigüedad, tamaño de equipo, ciudad de operación y objetivo a corto plazo), solo cuando uses \
            esas funciones.

            Nunca enviaremos tu contraseña, tu correo electrónico, tu número de identificación, tu fecha de \
            nacimiento ni tu fotografía.

            Puedes revocar este consentimiento en cualquier momento desde tu perfil. Desde ese momento no se \
            enviará ningún dato nuevo y las funciones de inteligencia artificial quedarán desactivadas. \
            Revocarlo no borra los roadmaps que ya se generaron.

            Si no aceptas, puedes seguir usando el resto de la plataforma con normalidad.""";

    private DocumentoConsentimientoIa() {
    }
}
