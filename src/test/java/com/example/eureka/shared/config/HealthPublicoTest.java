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
import org.springframework.boot.actuate.autoconfigure.endpoint.EndpointAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.endpoint.web.WebEndpointAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.health.HealthContributorAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.health.HealthEndpointAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.web.server.ManagementContextAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.web.servlet.ServletManagementContextAutoConfiguration;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GET /actuator/health es público para que DevOps verifique el estado sin token, y con
 * show-details=never no revela componentes ni detalles. El resto de actuator no está expuesto.
 * Usa la configuración real de application.properties y de WebSecurityConfig.
 */
@WebMvcTest(controllers = RecuperacionContrasenaController.class)
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class,
        HealthPublicoTest.IndicadorConDetalles.class})
@ImportAutoConfiguration({EndpointAutoConfiguration.class, WebEndpointAutoConfiguration.class,
        HealthContributorAutoConfiguration.class, HealthEndpointAutoConfiguration.class,
        ManagementContextAutoConfiguration.class, ServletManagementContextAutoConfiguration.class})
class HealthPublicoTest {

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

    /** Un componente con datos internos, como los que publicaría el indicador de la base de datos */
    @TestConfiguration
    static class IndicadorConDetalles {
        @Bean
        HealthIndicator baseDeDatos() {
            return () -> Health.up().withDetail("database", "PostgreSQL 17.2").withDetail("host", "postgres:5432").build();
        }
    }

    @Test
    void healthResponde200SinToken() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void healthNoRevelaComponentesNiDetalles() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(jsonPath("$.components").doesNotExist())
                .andExpect(jsonPath("$.details").doesNotExist())
                .andExpect(content().string(not(containsString("PostgreSQL"))))
                .andExpect(content().string(not(containsString("postgres:5432"))));
    }

    @Test
    void elComponenteDeHealthNoEsPublico() throws Exception {
        mockMvc.perform(get("/actuator/health/baseDeDatos"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser
    void losDemasEndpointsDeActuatorNoEstanExpuestosNiConSesion() throws Exception {
        mockMvc.perform(get("/actuator/info")).andExpect(status().isNotFound());
        mockMvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
        mockMvc.perform(get("/actuator/beans")).andExpect(status().isNotFound());
    }
}
