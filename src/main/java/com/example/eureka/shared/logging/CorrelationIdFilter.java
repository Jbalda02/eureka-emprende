package com.example.eureka.shared.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Asigna un identificador de correlación a cada petición (RNF-15) y lo deja en el MDC para que los
 * logs de una misma operación puedan agruparse. Si el cliente envía {@code X-Correlation-Id} con un
 * formato seguro se reutiliza; si no, se genera uno nuevo. Se devuelve en la misma cabecera.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String CABECERA = "X-Correlation-Id";
    public static final String CLAVE_MDC = "correlationId";

    /** Evita que un valor arbitrario del cliente inyecte texto en los logs */
    private static final Pattern FORMATO_VALIDO = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String recibido = request.getHeader(CABECERA);
        String correlationId = (recibido != null && FORMATO_VALIDO.matcher(recibido).matches())
                ? recibido
                : UUID.randomUUID().toString();

        MDC.put(CLAVE_MDC, correlationId);
        response.setHeader(CABECERA, correlationId);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(CLAVE_MDC);
        }
    }
}
