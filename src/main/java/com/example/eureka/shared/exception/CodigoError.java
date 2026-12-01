package com.example.eureka.shared.exception;

import org.springframework.http.HttpStatusCode;

/**
 * Códigos estables del campo {@code codigo} de {@link RespuestaError}. El frontend decide con ellos
 * qué mostrar, sin depender del texto del mensaje. Catálogo en {@code docs/api/errores.md}.
 */
public final class CodigoError {

    /** 400: Bean Validation, JSON mal formado, parámetros faltantes o de tipo incorrecto */
    public static final String DATOS_INVALIDOS = "DATOS_INVALIDOS";
    /** 400: regla de negocio incumplida */
    public static final String SOLICITUD_INVALIDA = "SOLICITUD_INVALIDA";
    /** 401: correo o contraseña incorrectos en el login */
    public static final String CREDENCIALES_INVALIDAS = "CREDENCIALES_INVALIDAS";
    /** 401: falta el token o no es válido */
    public static final String NO_AUTENTICADO = "NO_AUTENTICADO";
    /** 401: el token venció */
    public static final String SESION_EXPIRADA = "SESION_EXPIRADA";
    /** 403: recurso ajeno o rol sin permiso */
    public static final String ACCESO_DENEGADO = "ACCESO_DENEGADO";
    /** 404 */
    public static final String RECURSO_NO_ENCONTRADO = "RECURSO_NO_ENCONTRADO";
    /** 405 */
    public static final String METODO_NO_PERMITIDO = "METODO_NO_PERMITIDO";
    /** 409 */
    public static final String CONFLICTO = "CONFLICTO";
    /** 413 */
    public static final String ARCHIVO_DEMASIADO_GRANDE = "ARCHIVO_DEMASIADO_GRANDE";
    /** 415 */
    public static final String TIPO_CONTENIDO_NO_SOPORTADO = "TIPO_CONTENIDO_NO_SOPORTADO";
    /** 503 */
    public static final String SERVICIO_NO_DISPONIBLE = "SERVICIO_NO_DISPONIBLE";
    /** 500: error inesperado */
    public static final String ERROR_INTERNO = "ERROR_INTERNO";
    /** 400: la contraseña no cumple la política (registro y recuperación) */
    public static final String CONTRASENA_DEBIL = "CONTRASENA_DEBIL";
    /** 403: función de IA sin consentimiento vigente del dueño de los datos (RF-38, RNF-16) */
    public static final String CONSENTIMIENTO_REQUERIDO = "CONSENTIMIENTO_REQUERIDO";
    /** 409: se respondió a una versión del consentimiento que ya no es la actual */
    public static final String CONSENTIMIENTO_VERSION_DESACTUALIZADA = "CONSENTIMIENTO_VERSION_DESACTUALIZADA";
    /** 403: la sesión alcanzó su duración máxima y no se puede renovar (RF-39) */
    public static final String SESION_NO_RENOVABLE = "SESION_NO_RENOVABLE";
    /** 410: el código QR existe pero no se puede usar (QR no activo o emprendimiento no publicado; RF-06) */
    public static final String QR_NO_DISPONIBLE = "QR_NO_DISPONIBLE";
    /** 429: se superó un límite de frecuencia (hoy, el de las valoraciones públicas) */
    public static final String DEMASIADAS_SOLICITUDES = "DEMASIADAS_SOLICITUDES";
    /** 429: el usuario alcanzó su límite de mensajes al asistente en la ventana configurada (RF-21) */
    public static final String LIMITE_ASISTENTE_ALCANZADO = "LIMITE_ASISTENTE_ALCANZADO";
    /** 404: el emprendimiento existe pero aún no tiene roadmap (ni versionado ni heredado) */
    public static final String ROADMAP_NO_GENERADO = "ROADMAP_NO_GENERADO";
    /** 409: se intentó marcar a mano una tarea del roadmap que cierra el sistema por un hito (RF-13) */
    public static final String TAREA_AUTOMATICA = "TAREA_AUTOMATICA";

    private CodigoError() {
    }

    /**
     * Código genérico para un estado HTTP cuando la excepción no trae uno propio
     */
    public static String porEstado(HttpStatusCode status) {
        if (status.is5xxServerError()) {
            return status.value() == 503 ? SERVICIO_NO_DISPONIBLE : ERROR_INTERNO;
        }
        return switch (status.value()) {
            case 400 -> SOLICITUD_INVALIDA;
            case 401 -> NO_AUTENTICADO;
            case 403 -> ACCESO_DENEGADO;
            case 404 -> RECURSO_NO_ENCONTRADO;
            case 405 -> METODO_NO_PERMITIDO;
            case 409 -> CONFLICTO;
            case 413 -> ARCHIVO_DEMASIADO_GRANDE;
            case 415 -> TIPO_CONTENIDO_NO_SOPORTADO;
            default -> SOLICITUD_INVALIDA;
        };
    }
}
