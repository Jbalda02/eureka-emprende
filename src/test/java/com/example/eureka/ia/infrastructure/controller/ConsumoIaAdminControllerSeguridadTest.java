package com.example.eureka.ia.infrastructure.controller;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.ia.application.service.ReporteConsumoIaServiceImpl;
import com.example.eureka.ia.port.out.IConsumoIaRepository;
import com.example.eureka.ia.port.out.ProveedorIa;
import com.example.eureka.shared.config.WebSecurityConfig;
import com.example.eureka.shared.config.security.JwtAuthenticationEntryPoint;
import com.example.eureka.shared.config.security.JwtRequestFilter;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.util.List;

import static com.example.eureka.soporte.SesionesDePrueba.como;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Consumo de IA con la cadena de seguridad real y el servicio real (RF-33, RNF-03) */
@WebMvcTest(controllers = ConsumoIaAdminController.class)
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class,
        ReporteConsumoIaServiceImpl.class, ConsumoIaAdminControllerSeguridadTest.Reloj.class})
class ConsumoIaAdminControllerSeguridadTest {

    private static final String RUTA = "/v1/admin/consumo-ia";

    @TestConfiguration
    static class Reloj {
        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IConsumoIaRepository consumos;
    @MockitoBean
    private ProveedorIa proveedor;
    @MockitoBean
    private JwtUserDetailsService jwtUserDetailsService;
    @MockitoBean
    private JwtTokenUtil jwtTokenUtil;
    @MockitoBean
    private InvalidacionSesiones invalidacionSesiones;
    @MockitoBean
    private LimiteSolicitudesRecuperacion limiteSolicitudesRecuperacion;

    @BeforeEach
    void setUp() {
        when(consumos.agruparConsumo(any(), any(), anyString())).thenReturn(List.of());
        when(proveedor.nombre()).thenReturn("anthropic");
        when(proveedor.modelo()).thenReturn("claude-haiku-5-5");
        when(proveedor.esExterno()).thenReturn(true);
    }

    @Test
    void elAdministradorVeElConsumoConElModeloActivoYSuPrecio() throws Exception {
        mockMvc.perform(get(RUTA).param("desde", "2026-12-01").param("hasta", "2026-12-15")
                        .with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dias").value(15))
                .andExpect(jsonPath("$.moneda").value("USD"))
                .andExpect(jsonPath("$.porDia.length()").value(15))
                .andExpect(jsonPath("$.modeloActivo.modelo").value("claude-haiku-5-5"))
                .andExpect(jsonPath("$.modeloActivo.precio.entradaPorMillon").value(0.10))
                .andExpect(jsonPath("$.totales.llamadas").value(0));
    }

    @Test
    void unaFechaMalFormadaOUnRangoInvalidoDa400() throws Exception {
        mockMvc.perform(get(RUTA).param("desde", "15/12/2026").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get(RUTA).param("desde", "2026-12-15").param("hasta", "2026-12-01")
                        .with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
    }

    @Test
    void unEmprendedorNoVeElConsumo() throws Exception {
        mockMvc.perform(get(RUTA).with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        verify(consumos, never()).agruparConsumo(any(), any(), anyString());
    }

    @Test
    void sinSesionDa401() throws Exception {
        mockMvc.perform(get(RUTA))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }
}
