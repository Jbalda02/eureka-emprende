package com.example.eureka.ia.domain.model;

/**
 * Resultado que reciben el roadmap y el asistente: siempre trae contenido, del proveedor o de la plantilla
 * (RF-15). Si {@code degradado} es true, {@code motivo} y {@code mensajeContingencia} explican la causa.
 */
public record ResultadoIa<T>(T contenido, OrigenRespuestaIa origen, boolean degradado, TipoFallaIa motivo,
                             String mensajeContingencia, String proveedor, String modelo) {
}
