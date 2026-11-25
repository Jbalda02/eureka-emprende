package com.example.eureka.shared.config.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 401 de las peticiones sin sesión válida: cuerpo uniforme {status, codigo, message, timestamp}
 * en UTF-8 y SESION_EXPIRADA solo cuando el token venció.
 */
class JwtAuthenticationEntryPointTest {

    /** Como el ObjectMapper de Spring Boot: JavaTimeModule y fechas como texto ISO, no como arreglo */
    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json()
            .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();
    private JwtAuthenticationEntryPoint entryPoint;

    @BeforeEach
    void setUp() {
        entryPoint = new JwtAuthenticationEntryPoint(objectMapper);
    }

    @Test
    void sinTokenDevuelve401NoAutenticadoConElCuerpoUniforme() throws Exception {
        MockHttpServletResponse respuesta = responder(new MockHttpServletRequest("GET", "/v1/usuarios/perfil"));

        assertThat(respuesta.getStatus()).isEqualTo(401);
        assertThat(respuesta.getContentType()).startsWith("application/json");
        assertThat(respuesta.getCharacterEncoding()).isEqualToIgnoringCase(StandardCharsets.UTF_8.name());

        JsonNode cuerpo = objectMapper.readTree(respuesta.getContentAsString(StandardCharsets.UTF_8));
        assertThat(cuerpo.fieldNames()).toIterable().containsExactlyInAnyOrder("status", "codigo", "message", "timestamp");
        assertThat(cuerpo.get("status").asInt()).isEqualTo(401);
        assertThat(cuerpo.get("codigo").asText()).isEqualTo("NO_AUTENTICADO");
        // Las tildes deben llegar bien: el cuerpo se escribe en UTF-8
        assertThat(cuerpo.get("message").asText()).isEqualTo("Debes iniciar sesión para acceder a este recurso");
        assertThat(cuerpo.get("timestamp").isTextual()).isTrue();
    }

    @Test
    void conTokenVencidoDevuelve401SesionExpirada() throws Exception {
        MockHttpServletRequest peticion = new MockHttpServletRequest("GET", "/v1/usuarios/perfil");
        peticion.setAttribute("error", JwtAuthenticationEntryPoint.TOKEN_EXPIRADO);

        JsonNode cuerpo = objectMapper.readTree(responder(peticion).getContentAsString(StandardCharsets.UTF_8));

        assertThat(cuerpo.get("status").asInt()).isEqualTo(401);
        assertThat(cuerpo.get("codigo").asText()).isEqualTo("SESION_EXPIRADA");
        assertThat(cuerpo.get("message").asText()).isEqualTo("Tu sesión expiró. Inicia sesión nuevamente.");
    }

    @Test
    void conTokenInvalidoDevuelve401NoAutenticado() throws Exception {
        MockHttpServletRequest peticion = new MockHttpServletRequest("GET", "/v1/usuarios/perfil");
        peticion.setAttribute("error", "Token inválido");

        JsonNode cuerpo = objectMapper.readTree(responder(peticion).getContentAsString(StandardCharsets.UTF_8));

        assertThat(cuerpo.get("codigo").asText()).isEqualTo("NO_AUTENTICADO");
    }

    @Test
    void noExponeElMensajeDeLaExcepcionDeSpring() throws Exception {
        MockHttpServletResponse respuesta = responder(new MockHttpServletRequest("GET", "/v1/usuarios/perfil"));

        assertThat(respuesta.getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("Full authentication is required")
                .doesNotContain("Exception");
    }

    private MockHttpServletResponse responder(MockHttpServletRequest peticion) throws Exception {
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        entryPoint.commence(peticion, respuesta,
                new InsufficientAuthenticationException("Full authentication is required to access this resource"));
        return respuesta;
    }
}
