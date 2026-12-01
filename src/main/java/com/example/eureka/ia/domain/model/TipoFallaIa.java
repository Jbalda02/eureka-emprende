package com.example.eureka.ia.domain.model;

/**
 * Causa por la que no se pudo usar el proveedor de IA. Cada una se traduce en un mensaje de contingencia
 * comprensible para el usuario (RNF-04); el código no se expone en la API.
 */
public enum TipoFallaIa {

    /** Superó AI_TIMEOUT_SEGUNDOS */
    TIEMPO_AGOTADO("El asistente de IA tardó demasiado en responder."),
    /** 429 del proveedor (límite de frecuencia o de gasto) */
    CUOTA_AGOTADA("El servicio de IA alcanzó su límite de uso por ahora."),
    /** 5xx o sobrecarga del proveedor */
    NO_DISPONIBLE("El servicio de IA no está disponible en este momento."),
    /** Falla de red antes de recibir respuesta */
    CONEXION("El servicio de IA no está disponible en este momento."),
    /** Clave inválida, sin permisos o modelo inexistente: error de configuración del servidor */
    CONFIGURACION("El servicio de IA no está disponible en este momento."),
    /** El proveedor rechazó la solicitud por su formato (400/422) */
    SOLICITUD_INVALIDA("No pudimos obtener una recomendación personalizada esta vez."),
    /** El modelo declinó responder (stop_reason "refusal" o filtro de contenido) */
    RECHAZO("No pudimos obtener una recomendación personalizada esta vez."),
    /** La respuesta llegó vacía, truncada o sin el formato esperado */
    RESPUESTA_INVALIDA("No pudimos obtener una recomendación personalizada esta vez."),
    /** Cualquier otra excepción */
    ERROR_INESPERADO("El servicio de IA no está disponible en este momento.");

    private final String causa;

    TipoFallaIa(String causa) {
        this.causa = causa;
    }

    /** Mensaje de contingencia completo para el módulo que degradó */
    public String mensajeContingencia(ModuloIa modulo) {
        if (modulo == ModuloIa.ROADMAP) {
            String base = this == SOLICITUD_INVALIDA || this == RECHAZO || this == RESPUESTA_INVALIDA
                    ? "No pudimos obtener una recomendación personalizada esta vez." : causa;
            return base + " Te mostramos un roadmap base armado con tus datos; puedes regenerarlo más tarde.";
        }
        String base = this == SOLICITUD_INVALIDA || this == RECHAZO || this == RESPUESTA_INVALIDA
                ? "No pudimos obtener una respuesta personalizada esta vez." : causa;
        return base + " Te damos una respuesta básica con tus datos; intenta de nuevo en unos minutos.";
    }
}
