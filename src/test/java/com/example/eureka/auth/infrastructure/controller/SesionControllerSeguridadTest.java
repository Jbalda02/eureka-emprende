package com.example.eureka.auth.infrastructure.controller;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.auth.aplication.services.RenovacionSesionServiceImpl;
import com.example.eureka.auth.domain.Roles;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.shared.config.ClockConfig;
import com.example.eureka.shared.config.WebSecurityConfig;
import com.example.eureka.shared.config.security.JwtAuthenticationEntryPoint;
import com.example.eureka.shared.config.security.JwtRequestFilter;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import com.example.eureka.shared.util.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * POST /v1/auth/renovar-sesion (RF-39) con la cadena de seguridad, el filtro JWT, JwtTokenUtil y el
 * servicio de renovación reales. Solo el usuario y la invalidación de sesiones están simulados.
 */
@WebMvcTest(controllers = SesionController.class)
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class,
        JwtTokenUtil.class, RenovacionSesionServiceImpl.class, ClockConfig.class})
class SesionControllerSeguridadTest {

    private static final String RUTA = "/v1/auth/renovar-sesion";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtTokenUtil jwtTokenUtil;

    @MockitoBean
    private JwtUserDetailsService jwtUserDetailsService;
    @MockitoBean
    private InvalidacionSesiones invalidacionSesiones;
    @MockitoBean
    private LimiteSolicitudesRecuperacion limiteSolicitudesRecuperacion;

    private CustomUserDetails ana;

    @BeforeEach
    void setUp() {
        ana = usuario(true);
        when(jwtUserDetailsService.loadUserByUsername("ana@uees.edu.ec")).thenAnswer(inv -> ana);
        when(invalidacionSesiones.tokenInvalidado(eq(7), any())).thenReturn(false);
    }

    @Test
    void conUnTokenVigenteDevuelveUnTokenNuevoConElMismoCampoQueElLogin() throws Exception {
        mockMvc.perform(post(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtTokenUtil.generateToken(ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jwtToken").isNotEmpty())
                .andExpect(jsonPath("$.expiraEn").exists())
                .andExpect(jsonPath("$.inicioSesion").exists())
                .andExpect(jsonPath("$.renovableHasta").exists());
    }

    @Test
    void sinTokenDevuelve401NoAutenticado() throws Exception {
        mockMvc.perform(post(RUTA))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    void conUnTokenVencidoDevuelve401SesionExpirada() throws Exception {
        Instant ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        String vencido = jwtTokenUtil.generarTokenRenovado(ana, ahora.minus(Duration.ofHours(6)),
                ahora.minus(Duration.ofHours(6)), ahora.minusSeconds(1));

        mockMvc.perform(post(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + vencido))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SESION_EXPIRADA"));
    }

    @Test
    void conUnTokenAnteriorAUnRestablecimientoDevuelve401() throws Exception {
        when(invalidacionSesiones.tokenInvalidado(eq(7), any())).thenReturn(true);

        mockMvc.perform(post(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtTokenUtil.generateToken(ana)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"))
                .andExpect(jsonPath("$.jwtToken").doesNotExist());
    }

    @Test
    void conLaCuentaDesactivadaDevuelve401() throws Exception {
        String token = jwtTokenUtil.generateToken(ana);
        ana = usuario(false);

        mockMvc.perform(post(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    void conUnTokenAlteradoDevuelve401() throws Exception {
        String token = jwtTokenUtil.generateToken(ana);
        String alterado = token.substring(0, token.length() - 3) + (token.endsWith("AAA") ? "BBB" : "AAA");

        mockMvc.perform(post(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + alterado))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    private static CustomUserDetails usuario(boolean activo) {
        Usuarios usuario = new Usuarios();
        usuario.setId(7);
        usuario.setCorreo("ana@uees.edu.ec");
        usuario.setActivo(activo);
        usuario.setRol(new Roles(2, "EMPRENDEDOR"));
        return new CustomUserDetails(usuario, List.of(new SimpleGrantedAuthority("ROLE_EMPRENDEDOR")));
    }
}
