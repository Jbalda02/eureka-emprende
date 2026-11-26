package com.example.eureka.shared.logging;

import org.slf4j.Logger;
import org.slf4j.MDC;

/**
 * Log estructurado de operaciones críticas (RNF-15) con los campos mínimos en formato clave=valor:
 * módulo, operación, resultado, userId (cuando aplica) y correlationId. La marca de tiempo la agrega
 * el patrón de Logback.
 * <p>
 * Nunca se deben pasar como valores tokens, contraseñas ni otros secretos.
 */
public final class RegistroOperacion {

    private static final String FORMATO = "modulo={} operacion={} resultado={} userId={} correlationId={}";
    private static final String SIN_VALOR = "-";

    private RegistroOperacion() {
    }

    public static void info(Logger log, String modulo, String operacion, String resultado, Object userId) {
        log.info(FORMATO, modulo, operacion, resultado, valor(userId), correlationId());
    }

    public static void warn(Logger log, String modulo, String operacion, String resultado, Object userId) {
        log.warn(FORMATO, modulo, operacion, resultado, valor(userId), correlationId());
    }

    /**
     * Igual que {@link #info(Logger, String, String, String, Object)} con un dato adicional al final en
     * formato clave=valor (por ejemplo {@code emprendimientoId=5}). Nunca un token ni un secreto.
     */
    public static void info(Logger log, String modulo, String operacion, String resultado, Object userId,
                            String detalle) {
        log.info(FORMATO + " {}", modulo, operacion, resultado, valor(userId), correlationId(), detalle);
    }

    /** Igual que {@link #warn(Logger, String, String, String, Object)} con un dato adicional clave=valor */
    public static void warn(Logger log, String modulo, String operacion, String resultado, Object userId,
                            String detalle) {
        log.warn(FORMATO + " {}", modulo, operacion, resultado, valor(userId), correlationId(), detalle);
    }

    public static void error(Logger log, String modulo, String operacion, String resultado, Object userId,
                             Throwable causa) {
        log.error(FORMATO, modulo, operacion, resultado, valor(userId), correlationId(), causa);
    }

    private static Object valor(Object userId) {
        return userId == null ? SIN_VALOR : userId;
    }

    private static String correlationId() {
        String id = MDC.get(CorrelationIdFilter.CLAVE_MDC);
        return id == null ? SIN_VALOR : id;
    }
}
