package com.example.eureka.shared.config;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.auth.infrastructure.controller.RecuperacionContrasenaController;
import com.example.eureka.auth.port.in.RecuperacionContrasenaService;
import com.example.eureka.shared.config.security.JwtAuthenticationEntryPoint;
import com.example.eureka.shared.config.security.JwtRequestFilter;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * El frontend (otro origen: 4200 contra 8080) lee X-Correlation-Id para mostrar un "código de
 * referencia" en los errores. Sin Access-Control-Expose-Headers el navegador la oculta.
 * Usa la configuración CORS real de WebSecurityConfig y application.properties.
 */
@WebMvcTest(controllers = RecuperacionContrasenaController.class)
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class})
class CorsCorrelacionTest {

    private static final String FRONTEND = "http://localhost:4200";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RecuperacionContrasenaService recuperacionContrasenaService;

    @MockitoBean
    private JwtUserDetailsService jwtUserDetailsService;

    @MockitoBean
    private JwtTokenUtil jwtTokenUtil;

    @MockitoBean
    private InvalidacionSesiones invalidacionSesiones;

    @MockitoBean
    private LimiteSolicitudesRecuperacion limiteSolicitudesRecuperacion;

    @Test
    void unaRespuestaExitosaExponeLaCabeceraDeCorrelacion() throws Exception {
        mockMvc.perform(post("/v1/auth/recuperar-contrasena")
                        .header(HttpHeaders.ORIGIN, FRONTEND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"ana@uees.edu.ec\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString(CorrelationIdFilter.CABECERA)))
                .andExpect(header().exists(CorrelationIdFilter.CABECERA));
    }

    /** Los errores son justo donde el frontend necesita el código de referencia */
    @Test
    void unErrorTambienExponeLaCabeceraDeCorrelacion() throws Exception {
        mockMvc.perform(get("/v1/usuarios/perfil").header(HttpHeaders.ORIGIN, FRONTEND))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString(CorrelationIdFilter.CABECERA)))
                .andExpect(header().exists(CorrelationIdFilter.CABECERA));
    }

    @Test
    void elPreflightDelFrontendSigueAutorizado() throws Exception {
        mockMvc.perform(options("/v1/provincia")
                        .header(HttpHeaders.ORIGIN, FRONTEND)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND));
    }

    @Test
    void elPreflightDePatchEstaAutorizado() throws Exception {
        // El frontend marca tareas del roadmap con PATCH /v1/roadmap/tareas/{id}/estado (RF-13)
        mockMvc.perform(options("/v1/roadmap/tareas/1/estado")
                        .header(HttpHeaders.ORIGIN, FRONTEND)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PATCH")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS,
                        org.hamcrest.Matchers.containsString("PATCH")));
    }

    @Test
    void unOrigenNoPermitidoNoRecibeCabecerasCors() throws Exception {
        mockMvc.perform(get("/v1/usuarios/perfil").header(HttpHeaders.ORIGIN, "http://malicioso.example"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS));
    }
}
