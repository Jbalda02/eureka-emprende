package com.example.eureka.ia.domain.model;

/**
 * Falla de un adaptador de IA, ya clasificada. Nunca llega al cliente: el servicio de IA la convierte en
 * una respuesta degradada (RF-15). El mensaje es técnico y solo va al log; nunca lleva la clave ni el
 * prompt.
 */
public class ProveedorIaException extends RuntimeException {

    private final TipoFallaIa tipo;
    private final boolean reintentable;

    public ProveedorIaException(TipoFallaIa tipo, boolean reintentable, String mensaje) {
        this(tipo, reintentable, mensaje, null);
    }

    public ProveedorIaException(TipoFallaIa tipo, boolean reintentable, String mensaje, Throwable causa) {
        super(mensaje, causa);
        this.tipo = tipo;
        this.reintentable = reintentable;
    }

    public TipoFallaIa getTipo() {
        return tipo;
    }

    public boolean isReintentable() {
        return reintentable;
    }
}
