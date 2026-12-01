package com.example.eureka.parametros.domain.model;

import com.example.eureka.shared.exception.DatosInvalidosException;

import java.math.BigDecimal;

/**
 * Umbral de disparo de la autoevaluación (RF-10, RF-11b) y regla de disparo. Dominio de los valores límite
 * del Caso 1 (Entregable-04): promedio y umbral en [1.0, 5.0] estrellas, con paso de 0.1; se pide la
 * autoevaluación si y solo si {@code promedio < umbral}.
 */
public final class UmbralAutoevaluacion {

    public static final String CLAVE = "umbral_autoevaluacion";
    public static final BigDecimal MINIMO = new BigDecimal("1.0");
    public static final BigDecimal MAXIMO = new BigDecimal("5.0");
    public static final BigDecimal PASO = new BigDecimal("0.1");
    /** Valor inicial (el que estaba fijo en el código) y el que se usa si la fila falta o es ilegible */
    public static final BigDecimal POR_DEFECTO = new BigDecimal("2.0");

    private UmbralAutoevaluacion() {
    }

    /**
     * Valida un umbral nuevo.
     *
     * @return el umbral con un decimal (2 → 2.0, 2.50 → 2.5)
     * @throws DatosInvalidosException 400 fuera de [1.0, 5.0], con más de un decimal o nulo
     */
    public static BigDecimal validar(BigDecimal umbral) {
        if (umbral == null) {
            throw new DatosInvalidosException("umbral", "El umbral es obligatorio");
        }
        if (umbral.compareTo(MINIMO) < 0 || umbral.compareTo(MAXIMO) > 0) {
            throw new DatosInvalidosException("umbral", "El umbral debe estar entre 1.0 y 5.0");
        }
        if (umbral.stripTrailingZeros().scale() > 1) {
            throw new DatosInvalidosException("umbral", "El umbral admite un solo decimal");
        }
        return umbral.setScale(1);
    }

    /**
     * RF-10: ¿la valoración con este promedio pide una autoevaluación?
     *
     * @throws DatosInvalidosException 400 si el promedio o el umbral están fuera de [1.0, 5.0]
     */
    public static boolean debeSolicitarAutoevaluacion(BigDecimal promedio, BigDecimal umbral) {
        if (promedio == null || promedio.compareTo(MINIMO) < 0 || promedio.compareTo(MAXIMO) > 0) {
            throw new DatosInvalidosException("promedio", "El promedio de la valoración debe estar entre 1.0 y 5.0");
        }
        if (umbral == null || umbral.compareTo(MINIMO) < 0 || umbral.compareTo(MAXIMO) > 0) {
            throw new DatosInvalidosException("umbral", "El umbral debe estar entre 1.0 y 5.0");
        }
        return promedio.compareTo(umbral) < 0;
    }
}
