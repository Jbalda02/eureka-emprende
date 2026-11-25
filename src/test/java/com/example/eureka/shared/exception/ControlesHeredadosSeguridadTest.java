package com.example.eureka.shared.exception;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.autoevaluacion.infrastructure.controller.AutoevaluacionController;
import com.example.eureka.autoevaluacion.port.in.AutoevaluacionService;
import com.example.eureka.entrepreneurship.aplication.service.AccesoEmprendimientos;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.infrastructure.controller.TiposDescripcionEmprendimientoController;
import com.example.eureka.entrepreneurship.port.in.EmprendimientoService;
import com.example.eureka.entrepreneurship.port.in.TipoDescripcionEmprendimientoService;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.general.infrastructure.controller.CategoriasController;
import com.example.eureka.general.infrastructure.controller.CiudadController;
import com.example.eureka.general.infrastructure.controller.DeclaracionesFinalesController;
import com.example.eureka.general.infrastructure.controller.DescripcionesController;
import com.example.eureka.general.infrastructure.controller.OpcionesParticipacionComunidadController;
import com.example.eureka.general.infrastructure.controller.OpcionesPersonaJuridicaController;
import com.example.eureka.general.infrastructure.controller.ProvinciaController;
import com.example.eureka.general.infrastructure.controller.TiposEmprendimientoController;
import com.example.eureka.general.port.in.CategoriaService;
import com.example.eureka.general.port.in.CiudadService;
import com.example.eureka.general.port.in.DeclaracionesFinalesService;
import com.example.eureka.general.port.in.DescripcionesService;
import com.example.eureka.general.port.in.OpcionesParticipacionComunidadService;
import com.example.eureka.general.port.in.OpcionesPersonaJuridicaService;
import com.example.eureka.general.port.in.ProvinciaService;
import com.example.eureka.general.port.in.TiposEmprendimientoService;
import com.example.eureka.metricas.infrastructure.controller.MetricasController;
import com.example.eureka.metricas.infrastructure.controller.MetricasGeneralesController;
import com.example.eureka.metricas.port.in.EmprendimientoMetricasService;
import com.example.eureka.metricas.port.in.MetricasBasicasService;
import com.example.eureka.metricas.port.in.MetricasGeneralesService;
import com.example.eureka.metricas.port.in.MetricasPreguntaService;
import com.example.eureka.shared.config.WebSecurityConfig;
import com.example.eureka.shared.config.security.JwtAuthenticationEntryPoint;
import com.example.eureka.shared.config.security.JwtRequestFilter;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import com.example.eureka.solicitudes.port.out.ISolicitudAprobacionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.example.eureka.soporte.SesionesDePrueba.como;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Controles heredados (RNF-03): escribir catálogos, ver todas las autoevaluaciones y las métricas
 * generales o de otros emprendimientos es solo para ADMINISTRADOR; las lecturas públicas del registro y
 * de la vitrina siguen sin sesión. El emprendimiento 3 es del usuario 7.
 */
@WebMvcTest(controllers = {CategoriasController.class, CiudadController.class, DeclaracionesFinalesController.class,
        DescripcionesController.class, OpcionesParticipacionComunidadController.class,
        OpcionesPersonaJuridicaController.class, ProvinciaController.class, TiposEmprendimientoController.class,
        TiposDescripcionEmprendimientoController.class, AutoevaluacionController.class, MetricasController.class,
        MetricasGeneralesController.class})
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class,
        AccesoEmprendimientos.class})
class ControlesHeredadosSeguridadTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean private CategoriaService categoriaService;
    @MockitoBean private CiudadService ciudadService;
    @MockitoBean private DeclaracionesFinalesService declaracionesFinalesService;
    @MockitoBean private DescripcionesService descripcionesService;
    @MockitoBean private OpcionesParticipacionComunidadService opcionesParticipacionComunidadService;
    @MockitoBean private OpcionesPersonaJuridicaService opcionesPersonaJuridicaService;
    @MockitoBean private ProvinciaService provinciaService;
    @MockitoBean private TiposEmprendimientoService tiposEmprendimientoService;
    @MockitoBean private TipoDescripcionEmprendimientoService tipoDescripcionEmprendimientoService;
    @MockitoBean private AutoevaluacionService autoevaluacionService;
    @MockitoBean private EmprendimientoMetricasService emprendimientoMetricasService;
    @MockitoBean private MetricasBasicasService metricasBasicasService;
    @MockitoBean private EmprendimientoService emprendimientoService;
    @MockitoBean private MetricasGeneralesService metricasGeneralesService;
    @MockitoBean private MetricasPreguntaService metricasPreguntaService;
    @MockitoBean private IEmprendimientosRepository emprendimientosRepository;
    @MockitoBean private ISolicitudAprobacionRepository solicitudAprobacionRepository;
    @MockitoBean private JwtUserDetailsService jwtUserDetailsService;
    @MockitoBean private JwtTokenUtil jwtTokenUtil;
    @MockitoBean private InvalidacionSesiones invalidacionSesiones;
    @MockitoBean private LimiteSolicitudesRecuperacion limiteSolicitudesRecuperacion;

    // ---------------------------------------------------------------- catálogos heredados

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
            "POST, /v1/ciudad/crear", "PUT, /v1/ciudad/actualizar/1", "DELETE, /v1/ciudad/eliminar/1",
            "POST, /v1/provincia/crear", "PUT, /v1/provincia/actualizar/1", "DELETE, /v1/provincia/eliminar/1",
            "POST, /v1/tipos-emprendimiento/crear", "PUT, /v1/tipos-emprendimiento/actualizar/1",
            "DELETE, /v1/tipos-emprendimiento/eliminar/1",
            "DELETE, /v1/categorias/eliminar/1",
            "POST, /v1/descripciones/crear", "PUT, /v1/descripciones/actualizar/1", "DELETE, /v1/descripciones/eliminar/1",
            "POST, /v1/declaraciones-finales/crear", "DELETE, /v1/declaraciones-finales/eliminar/1",
            "POST, /v1/opciones-participacion-comunidad/crear", "DELETE, /v1/opciones-participacion-comunidad/eliminar/1",
            "POST, /v1/opciones-persona-juridica/crear", "DELETE, /v1/opciones-persona-juridica/eliminar/1",
            "POST, /v1/tipos-descripcion-emprendimiento/crear", "DELETE, /v1/tipos-descripcion-emprendimiento/eliminar/1"})
    void unEmprendedorNoPuedeEscribirCatalogosHeredados(String metodo, String ruta) throws Exception {
        mockMvc.perform(escritura(metodo, ruta).with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({"POST, /v1/ciudad/crear", "DELETE, /v1/provincia/eliminar/1", "PUT, /v1/tipos-emprendimiento/actualizar/1",
            "POST, /v1/descripciones/crear", "DELETE, /v1/tipos-descripcion-emprendimiento/eliminar/1"})
    void unAdministradorSiPuedeEscribirlos(String metodo, String ruta) throws Exception {
        mockMvc.perform(escritura(metodo, ruta).with(como(2, "ADMINISTRADOR")))
                .andExpect(status().is2xxSuccessful());
    }

    /** La regla está en la cadena de seguridad: 403 antes de leer el cuerpo, aunque esté mal formado */
    @Test
    void conUnCuerpoMalFormadoUnEmprendedorRecibe403YNo400() throws Exception {
        mockMvc.perform(request(HttpMethod.POST, "/v1/ciudad/crear").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{no es json"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        mockMvc.perform(request(HttpMethod.POST, "/v1/metricas/save").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{no es json"))
                .andExpect(status().isForbidden());
    }

    @Test
    void sinSesionEscribirUnCatalogoDevuelve401() throws Exception {
        mockMvc.perform(escritura("POST", "/v1/ciudad/crear"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    void lasEscriturasNoLleganAlServicioSinPermiso() throws Exception {
        mockMvc.perform(escritura("POST", "/v1/ciudad/crear").with(como(7, "EMPRENDEDOR")));
        mockMvc.perform(escritura("DELETE", "/v1/provincia/eliminar/1").with(como(7, "EMPRENDEDOR")));
        verify(ciudadService, never()).guardar(any());
        verify(provinciaService, never()).eliminarProvincia(any());
    }

    /** El formulario de registro y la vitrina los leen sin sesión: no deben cambiar */
    @ParameterizedTest
    @ValueSource(strings = {"/v1/ciudad", "/v1/provincia", "/v1/categorias", "/v1/tipos-emprendimiento",
            "/v1/ciudad/provincia/1"})
    void lasLecturasPublicasSiguenSinSesion(String ruta) throws Exception {
        mockMvc.perform(get(ruta)).andExpect(status().isOk());
    }

    @Test
    void lasLecturasDeCatalogosConSesionDeEmprendedorSiguenPermitidas() throws Exception {
        mockMvc.perform(get("/v1/descripciones").with(como(7, "EMPRENDEDOR"))).andExpect(status().isOk());
        mockMvc.perform(get("/v1/opciones-persona-juridica").with(como(7, "EMPRENDEDOR"))).andExpect(status().isOk());
        mockMvc.perform(get("/v1/tipos-descripcion-emprendimiento").with(como(7, "EMPRENDEDOR"))).andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- autoevaluaciones

    @Test
    void unEmprendedorSoloListaLasAutoevaluacionesDeSusEmprendimientos() throws Exception {
        when(autoevaluacionService.listarAutoevaluacionesDeUsuario(eq(7), any()))
                .thenReturn(org.springframework.data.domain.Page.empty());
        mockMvc.perform(get("/v1/autoevaluacion").with(como(7, "EMPRENDEDOR"))).andExpect(status().isOk());

        verify(autoevaluacionService).listarAutoevaluacionesDeUsuario(eq(7), any());
        verify(autoevaluacionService, never()).listarAutoevaluaciones(any());
    }

    @Test
    void unAdministradorListaTodasLasAutoevaluaciones() throws Exception {
        when(autoevaluacionService.listarAutoevaluaciones(any())).thenReturn(org.springframework.data.domain.Page.empty());
        mockMvc.perform(get("/v1/autoevaluacion").with(como(2, "ADMINISTRADOR"))).andExpect(status().isOk());

        verify(autoevaluacionService).listarAutoevaluaciones(any());
    }

    @Test
    void elDetalleDeUnaAutoevaluacionSePideConElUsuarioYElRolDelToken() throws Exception {
        when(autoevaluacionService.obtenerDetalleAutoevaluacion(eq(5L), eq(9), eq(false), any()))
                .thenThrow(new AccesoDenegadoException("No tienes permiso para ver esta autoevaluación"));
        when(autoevaluacionService.obtenerDetalleAutoevaluacion(eq(5L), eq(2), eq(true), any()))
                .thenReturn(org.springframework.data.domain.Page.empty());

        mockMvc.perform(get("/v1/autoevaluacion/5/detalle").with(como(9, "EMPRENDEDOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/autoevaluacion/5/detalle").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isOk());
        verify(autoevaluacionService).obtenerDetalleAutoevaluacion(eq(5L), eq(2), eq(true), any());
    }

    @Test
    void sinSesionLasAutoevaluacionesDevuelven401() throws Exception {
        mockMvc.perform(get("/v1/autoevaluacion")).andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- métricas

    @ParameterizedTest
    @ValueSource(strings = {"/v1/metricas-generales/emprendimientos/mas-vistos", "/v1/metricas-generales/valoracion/desc",
            "/v1/metricas-generales/categoria/mayor-vista", "/v1/metricas-generales/pregunta/1",
            "/v1/metricas/cantidad-visualizacion"})
    void lasMetricasGeneralesSonSoloParaAdministradores(String ruta) throws Exception {
        mockMvc.perform(get(ruta).with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
    }

    @Test
    void elAdministradorVeLasMetricasGenerales() throws Exception {
        when(metricasGeneralesService.findAllOrderByVistasDesc()).thenReturn(List.of());
        mockMvc.perform(get("/v1/metricas-generales/emprendimientos/mas-vistos").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isOk());
    }

    @Test
    void lasMetricasDeUnEmprendimientoSonDeSuDuenoODelAdministrador() throws Exception {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimientoDe(7)));
        String ruta = "/v1/metricas/filtros/2020-01-01T00:00:00/2030-01-01T00:00:00/3";

        mockMvc.perform(get(ruta).with(como(7, "EMPRENDEDOR"))).andExpect(status().isOk());
        mockMvc.perform(get(ruta).with(como(2, "ADMINISTRADOR"))).andExpect(status().isOk());
        mockMvc.perform(get(ruta).with(como(9, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        verify(emprendimientoMetricasService, org.mockito.Mockito.times(2))
                .getEmprendimientosFiltros(any(LocalDateTime.class), any(LocalDateTime.class), eq(3));
    }

    @Test
    void unRangoDeFechasInvertidoDevuelve400ConElCampo() throws Exception {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimientoDe(7)));

        mockMvc.perform(get("/v1/metricas/filtros/2030-01-01T00:00:00/2020-01-01T00:00:00/3").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.errores[0].campo").value("fechaInicio"));
    }

    @Test
    void escribirMetricasEsSoloParaAdministradores() throws Exception {
        mockMvc.perform(request(HttpMethod.POST, "/v1/metricas/save").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"idEmprendimiento\":9,\"valor\":\"100\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(request(HttpMethod.PUT, "/v1/metricas/update").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"id\":1,\"valor\":\"100\"}"))
                .andExpect(status().isForbidden());
        verify(emprendimientoMetricasService, never()).save(any());
        verify(emprendimientoMetricasService, never()).update(any());
    }

    // ---------------------------------------------------------------- utilidades

    private static MockHttpServletRequestBuilder escritura(String metodo, String ruta) {
        return request(HttpMethod.valueOf(metodo), ruta).contentType(MediaType.APPLICATION_JSON).content("{}");
    }

    private static Emprendimientos emprendimientoDe(int idDueno) {
        Usuarios dueno = new Usuarios();
        dueno.setId(idDueno);
        Emprendimientos emprendimiento = new Emprendimientos();
        emprendimiento.setId(3);
        emprendimiento.setUsuarios(dueno);
        return emprendimiento;
    }
}
