package com.example.eureka.parametros.infrastructure.controller;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.parametros.application.service.ParametrosServiceImpl;
import com.example.eureka.parametros.domain.model.ParametroSistema;
import com.example.eureka.parametros.domain.model.UmbralAutoevaluacion;
import com.example.eureka.parametros.port.out.IParametroSistemaRepository;
import com.example.eureka.shared.config.WebSecurityConfig;
import com.example.eureka.shared.config.security.JwtAuthenticationEntryPoint;
import com.example.eureka.shared.config.security.JwtRequestFilter;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.util.Optional;

import static com.example.eureka.soporte.SesionesDePrueba.como;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Umbral configurable con la cadena de seguridad real y el servicio real (RF-11b, RNF-03) */
@WebMvcTest(controllers = ParametrosController.class)
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class,
        ParametrosServiceImpl.class, ParametrosControllerSeguridadTest.Reloj.class})
class ParametrosControllerSeguridadTest {

    private static final String RUTA = "/v1/admin/parametros/umbral-autoevaluacion";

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
    private IParametroSistemaRepository repositorio;
    @MockitoBean
    private JwtUserDetailsService jwtUserDetailsService;
    @MockitoBean
    private JwtTokenUtil jwtTokenUtil;
    @MockitoBean
    private InvalidacionSesiones invalidacionSesiones;
    @MockitoBean
    private LimiteSolicitudesRecuperacion limiteSolicitudesRecuperacion;

    private ParametroSistema fila;

    @BeforeEach
    void setUp() {
        fila = new ParametroSistema();
        fila.setClave(UmbralAutoevaluacion.CLAVE);
        fila.setValor("2.0");
        when(repositorio.findById(UmbralAutoevaluacion.CLAVE)).thenReturn(Optional.of(fila));
        when(repositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void elAdministradorLeeElUmbral() throws Exception {
        mockMvc.perform(get(RUTA).with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.umbral").value(2.0))
                .andExpect(jsonPath("$.minimo").value(1.0))
                .andExpect(jsonPath("$.maximo").value(5.0))
                .andExpect(jsonPath("$.paso").value(0.1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.0", "1.1", "3.0", "4.9", "5.0"})
    void elAdministradorCambiaElUmbralDentroDelRango(String valor) throws Exception {
        mockMvc.perform(put(RUTA).with(como(2, "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"umbral\":" + valor + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.umbral").value(Double.parseDouble(valor)))
                .andExpect(jsonPath("$.idUsuarioActualizacion").value(2));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.9", "5.1", "2.55"})
    void unUmbralFueraDeRangoOConDosDecimalesDa400(String valor) throws Exception {
        mockMvc.perform(put(RUTA).with(como(2, "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"umbral\":" + valor + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.errores[0].campo").value("umbral"));
        verify(repositorio, never()).save(any());
    }

    @Test
    void sinUmbralDa400() throws Exception {
        mockMvc.perform(put(RUTA).with(como(2, "ADMINISTRADOR")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
    }

    @Test
    void unEmprendedorNoLeeNiCambiaElUmbral() throws Exception {
        mockMvc.perform(get(RUTA).with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        // 403 antes de validar el cuerpo, aunque venga mal formado
        mockMvc.perform(put(RUTA).with(como(7, "EMPRENDEDOR")).contentType(MediaType.APPLICATION_JSON).content("{x"))
                .andExpect(status().isForbidden());
        verify(repositorio, never()).save(any());
    }

    @Test
    void sinSesionDa401() throws Exception {
        mockMvc.perform(get(RUTA))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }
}
