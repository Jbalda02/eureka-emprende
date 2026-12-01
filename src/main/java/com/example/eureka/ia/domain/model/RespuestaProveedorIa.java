package com.example.eureka.ia.domain.model;

/**
 * Respuesta correcta de un adaptador, con los datos de consumo si el proveedor los informa (RF-33).
 *
 * @param modelo modelo que respondió (con los fallbacks del servidor puede no ser el pedido)
 */
public record RespuestaProveedorIa<T>(T contenido, String modelo, Long tokensEntrada, Long tokensSalida) {

    public static <T> RespuestaProveedorIa<T> sinConsumo(T contenido, String modelo) {
        return new RespuestaProveedorIa<>(contenido, modelo, null, null);
    }
}
