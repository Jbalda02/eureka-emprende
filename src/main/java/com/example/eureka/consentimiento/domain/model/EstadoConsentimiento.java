package com.example.eureka.consentimiento.domain.model;

/** Estado del consentimiento de un usuario respecto de la versión actual del documento */
public enum EstadoConsentimiento {
    /** Nunca decidió */
    SIN_REGISTRO,
    /** Aceptó la versión actual: vigente */
    ACEPTADO,
    /** Aceptó una versión que ya no es la actual */
    VERSION_ANTERIOR,
    RECHAZADO,
    REVOCADO;

    /** Hay que mostrarle el documento para que decida */
    public boolean requiereDecision() {
        return this == SIN_REGISTRO || this == VERSION_ANTERIOR;
    }
}
