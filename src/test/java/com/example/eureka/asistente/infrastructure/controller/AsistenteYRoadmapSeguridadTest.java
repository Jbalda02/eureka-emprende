package com.example.eureka.asistente.infrastructure.controller;

import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.MensajeDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.RespuestaChatDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.UsoDTO;
import com.example.eureka.asistente.port.in.AsistenteService;
import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.roadmap.domain.model.EstadoTarea;
import com.example.eureka.roadmap.infrastructure.controller.RoadmapController;
import com.example.eureka.roadmap.port.in.RoadmapService;
import com.example.eureka.shared.config.WebSecurityConfig;
import com.example.eureka.shared.config.security.JwtAuthenticationEntryPoint;
import com.example.eureka.shared.config.security.JwtRequestFilter;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static com.example.eureka.soporte.SesionesDePrueba.como;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rutas del asistente y del roadmap con la cadena de seguridad real (RNF-03) y el cuerpo uniforme de errores */
@WebMvcTest(controllers = {AsistenteController.class, RoadmapController.class})
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class})
class AsistenteYRoadmapSeguridadTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AsistenteService asistenteService;
    @MockitoBean
    private RoadmapService roadmapService;
    @MockitoBean
    private JwtUserDetailsService jwtUserDetailsService;
    @MockitoBean
    private JwtTokenUtil jwtTokenUtil;
    @MockitoBean
    private InvalidacionSesiones invalidacionSesiones;
    @MockitoBean
    private LimiteSolicitudesRecuperacion limiteSolicitudesRecuperacion;

    @Test
    void elEmprendedorEnviaUnMensajeYRecibe201ConLaRespuesta() throws Exception {
        Instant ahora = Instant.parse("2026-12-01T15:00:00Z");
        when(asistenteService.enviar(eq(7), any())).thenReturn(new RespuestaChatDTO(5L,
                new MensajeDTO(41L, "USUARIO", "hola", ahora, null, false),
                new MensajeDTO(42L, "ASISTENTE", "¡Hola!", ahora, "PLANTILLA", true),
                "El asistente de IA tardó demasiado...", new UsoDTO(30, 1, 29L, 24, null)));

        mockMvc.perform(post("/v1/asistente/mensajes").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"mensaje\":\"hola\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idConversacion").value(5))
                .andExpect(jsonPath("$.respuesta.degradado").value(true))
                .andExpect(jsonPath("$.respuesta.origen").value("PLANTILLA"))
                .andExpect(jsonPath("$.uso.restantes").value(29));
    }

    @Test
    void unAdministradorNoUsaElAsistente() throws Exception {
        mockMvc.perform(post("/v1/asistente/mensajes").with(como(2, "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"mensaje\":\"hola\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        mockMvc.perform(get("/v1/asistente/conversaciones").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isForbidden());
        verify(asistenteService, never()).enviar(anyInt(), any());
    }

    @Test
    void sinSesionDa401() throws Exception {
        mockMvc.perform(get("/v1/asistente/uso")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v1/roadmap/emprendimiento/3")).andExpect(status().isUnauthorized());
    }

    @Test
    void unMensajeVacioODemasiadoLargoDa400PorCampo() throws Exception {
        mockMvc.perform(post("/v1/asistente/mensajes").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"mensaje\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.errores[0].campo").value("mensaje"));
        mockMvc.perform(post("/v1/asistente/mensajes").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"mensaje\":\"" + "a".repeat(1001) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("mensaje"));
        verify(asistenteService, never()).enviar(anyInt(), any());
    }

    @Test
    void unMensajeDe1000CaracteresSeAcepta() throws Exception {
        mockMvc.perform(post("/v1/asistente/mensajes").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"mensaje\":\"" + "a".repeat(1000) + "\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void elLimiteDelAsistenteSaleComo429ConSuCodigo() throws Exception {
        when(asistenteService.enviar(eq(7), any())).thenThrow(new BusinessException(HttpStatus.TOO_MANY_REQUESTS,
                CodigoError.LIMITE_ASISTENTE_ALCANZADO, "Alcanzaste el límite de 30 mensajes al asistente en 24 horas."));

        mockMvc.perform(post("/v1/asistente/mensajes").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"mensaje\":\"hola\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.codigo").value("LIMITE_ASISTENTE_ALCANZADO"));
    }

    @Test
    void lasPreguntasSugeridasYElUsoSonParaElEmprendedor() throws Exception {
        mockMvc.perform(get("/v1/asistente/preguntas-sugeridas").with(como(7, "EMPRENDEDOR"))).andExpect(status().isOk());
        mockMvc.perform(get("/v1/asistente/uso").with(como(7, "EMPRENDEDOR"))).andExpect(status().isOk());
        verify(asistenteService).uso(7);
    }

    // ---------------------------------------------------------------- roadmap

    @Test
    void misRoadmapsEsSoloParaEmprendedores() throws Exception {
        mockMvc.perform(get("/v1/roadmap/mis-roadmaps").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isForbidden());
        verify(roadmapService, never()).misRoadmaps();
    }

    @Test
    void generarResponde201() throws Exception {
        mockMvc.perform(post("/v1/roadmap/emprendimiento/3/generar").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isCreated());
        verify(roadmapService).generar(3);
    }

    @Test
    void sinRoadmapElGetDa404ConCodigoPropio() throws Exception {
        when(roadmapService.obtener(3)).thenThrow(new BusinessException(HttpStatus.NOT_FOUND,
                CodigoError.ROADMAP_NO_GENERADO, "El emprendimiento aún no tiene roadmap"));

        mockMvc.perform(get("/v1/roadmap/emprendimiento/3").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("ROADMAP_NO_GENERADO"));
    }

    @Test
    void unEstadoDeTareaInvalidoDa400YUnaTareaDeHito409() throws Exception {
        mockMvc.perform(patch("/v1/roadmap/tareas/5/estado").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"HECHA\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
        mockMvc.perform(patch("/v1/roadmap/tareas/5/estado").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        when(roadmapService.cambiarEstadoTarea(6L, EstadoTarea.COMPLETADA)).thenThrow(new BusinessException(
                HttpStatus.CONFLICT, CodigoError.TAREA_AUTOMATICA, "Esta tarea se completa sola."));
        mockMvc.perform(patch("/v1/roadmap/tareas/6/estado").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"COMPLETADA\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("TAREA_AUTOMATICA"));
        verify(roadmapService, never()).cambiarEstadoTarea(eq(5L), any());
    }

    @Test
    void unAdministradorNoMarcaTareasNiDaRetroalimentacion() throws Exception {
        mockMvc.perform(patch("/v1/roadmap/tareas/5/estado").with(como(2, "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"COMPLETADA\"}"))
                .andExpect(status().isForbidden());
        verify(roadmapService, never()).cambiarEstadoTarea(anyLong(), any());
    }

    @Test
    void elCatalogoDeHitosEsParaCualquierSesion() throws Exception {
        mockMvc.perform(get("/v1/roadmap/hitos").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_JSON_VALUE));
    }
}
