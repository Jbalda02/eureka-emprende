package com.example.eureka.shared.config.security;

import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.RespuestaError;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 401 para las peticiones sin sesión válida a endpoints protegidos, con el cuerpo uniforme
 * {@link RespuestaError} (catálogo en {@code docs/api/errores.md}).
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    /** Valor que deja {@link JwtRequestFilter} en el atributo "error" cuando el token venció */
    static final String TOKEN_EXPIRADO = "Token expirado";

    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
            throws IOException {
        boolean expirada = TOKEN_EXPIRADO.equals(request.getAttribute("error"));
        RespuestaError cuerpo = expirada
                ? RespuestaError.de(HttpStatus.UNAUTHORIZED, CodigoError.SESION_EXPIRADA,
                "Tu sesión expiró. Inicia sesión nuevamente.")
                : RespuestaError.de(HttpStatus.UNAUTHORIZED, CodigoError.NO_AUTENTICADO,
                "Debes iniciar sesión para acceder a este recurso");

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), cuerpo);
    }
}
