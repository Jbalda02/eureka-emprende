package com.example.eureka.consentimiento.infrastructure.controller;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.consentimiento.application.service.ConsentimientoIaServiceImpl;
import com.example.eureka.consentimiento.domain.model.EstadoConsentimiento;
import com.example.eureka.consentimiento.infrastructure.dto.response.EstadoConsentimientoDTO;
import com.example.eureka.consentimiento.port.in.ConsentimientoIaService;
import com.example.eureka.shared.config.WebSecurityConfig;
import com.example.eureka.shared.config.security.JwtAuthenticationEntryPoint;
import com.example.eureka.shared.config.security.JwtRequestFilter;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static com.example.eureka.soporte.SesionesDePrueba.como;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Endpoints de consentimiento con la cadena de seguridad real (RF-38, RNF-03) */
@WebMvcTest(controllers = ConsentimientoIaController.class)
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class})
class ConsentimientoIaControllerSeguridadTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConsentimientoIaService consentimientoIaService;
    @MockitoBean
    private JwtUserDetailsService jwtUserDetailsService;
    @MockitoBean
    private JwtTokenUtil jwtTokenUtil;
    @MockitoBean
    private InvalidacionSesiones invalidacionSesiones;
    @MockitoBean
    private LimiteSolicitudesRecuperacion limiteSolicitudesRecuperacion;

    @Test
    void unEmprendedorAceptaYRecibe201ConElEstado() throws Exception {
        when(consentimientoIaService.registrar(7, "1.2", true)).thenReturn(new EstadoConsentimientoDTO(true,
                EstadoConsentimiento.ACEPTADO, false, "1.2", "1.2", List.of(), null));

        mockMvc.perform(post("/v1/consentimiento-ia").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":\"1.2\",\"aceptado\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.vigente").value(true))
                .andExpect(jsonPath("$.estado").value("ACEPTADO"));
    }

    @Test
    void sinVersionNiDecisionDevuelve400() throws Exception {
        mockMvc.perform(post("/v1/consentimiento-ia").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
        verify(consentimientoIaService, never()).registrar(any(), anyString(), anyBoolean());
    }

    @Test
    void sinSesionDevuelve401() throws Exception {
        mockMvc.perform(get("/v1/consentimiento-ia/estado"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    void unAdministradorNoDecideSobreDatosDeEmprendedorPeroSiAudita() throws Exception {
        mockMvc.perform(post("/v1/consentimiento-ia").with(como(2, "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":\"1.2\",\"aceptado\":true}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        mockMvc.perform(delete("/v1/consentimiento-ia").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isForbidden());

        when(consentimientoIaService.historialDeUsuario(7)).thenReturn(List.of());
        mockMvc.perform(get("/v1/consentimiento-ia/admin/usuarios/7/historial").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isOk());
    }

    @Test
    void unEmprendedorNoVeElHistorialDeOtros() throws Exception {
        mockMvc.perform(get("/v1/consentimiento-ia/admin/usuarios/9/historial").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden());
        verify(consentimientoIaService, never()).historialDeUsuario(any());
    }

    @Test
    void elDocumentoLoPuedeLeerCualquierUsuarioConSesion() throws Exception {
        when(consentimientoIaService.documentoVigente()).thenReturn(
                new ConsentimientoIaServiceImpl(null, null, null).documentoVigente());

        mockMvc.perform(get("/v1/consentimiento-ia/documento").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value("1.2"))
                .andExpect(jsonPath("$.alcance[0]").value("ROADMAP"))
                .andExpect(jsonPath("$.fechaPublicacion").value("2026-12-01"));
    }
}
