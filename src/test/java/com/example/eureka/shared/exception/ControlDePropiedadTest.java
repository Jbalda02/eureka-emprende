package com.example.eureka.shared.exception;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.auth.aplication.services.UsuariosServiceImpl;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.entrepreneurship.aplication.service.AccesoEmprendimientos;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.infrastructure.controller.EmprendimientoController;
import com.example.eureka.entrepreneurship.infrastructure.dto.request.EmprendimientoRequestDTO;
import com.example.eureka.entrepreneurship.port.in.EmprendimientoService;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.notificacion.infrastructure.controller.NotificacionController;
import com.example.eureka.notificacion.port.in.NotificacionService;
import com.example.eureka.shared.config.WebSecurityConfig;
import com.example.eureka.shared.config.security.JwtAuthenticationEntryPoint;
import com.example.eureka.shared.config.security.JwtRequestFilter;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import com.example.eureka.shared.util.SecurityUtils;
import com.example.eureka.solicitudes.application.service.SolicitudAprobacionService;
import com.example.eureka.solicitudes.domain.model.SolicitudAprobacion;
import com.example.eureka.solicitudes.infrastructure.controller.SolicitudAprobacionController;
import com.example.eureka.solicitudes.infrastructure.controller.SolicitudEmprendimientoController;
import com.example.eureka.solicitudes.port.in.SolicitudEmprendimientoService;
import com.example.eureka.solicitudes.port.out.ISolicitudAprobacionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Optional;

import static com.example.eureka.soporte.SesionesDePrueba.como;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Controles de propiedad (RNF-03, IDOR): el usuario autenticado solo opera sobre sus emprendimientos,
 * solicitudes y notificaciones; un ADMINISTRADOR, según corresponda. El emprendimiento 3 es del usuario
 * 7; el usuario 9 es otro emprendedor y el 2, un administrador.
 */
@WebMvcTest(controllers = {EmprendimientoController.class, SolicitudAprobacionController.class,
        NotificacionController.class, SolicitudEmprendimientoController.class})
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class,
        AccesoEmprendimientos.class})
class ControlDePropiedadTest {

    private static final String DATA = "{\"usuarioId\":99,\"tipoAccion\":\"BORRADOR\",\"emprendimiento\":{}}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmprendimientoService emprendimientoService;
    @MockitoBean
    private UsuariosServiceImpl usuariosServiceImpl;
    @MockitoBean
    private IEmprendimientosRepository emprendimientosRepository;
    @MockitoBean
    private ISolicitudAprobacionRepository solicitudAprobacionRepository;
    @MockitoBean
    private SolicitudAprobacionService solicitudAprobacionService;
    @MockitoBean
    private NotificacionService notificacionService;
    @MockitoBean
    private SecurityUtils securityUtils;
    @MockitoBean
    private SolicitudEmprendimientoService solicitudEmprendimientoService;
    @MockitoBean
    private JwtUserDetailsService jwtUserDetailsService;
    @MockitoBean
    private JwtTokenUtil jwtTokenUtil;
    @MockitoBean
    private InvalidacionSesiones invalidacionSesiones;
    @MockitoBean
    private LimiteSolicitudesRecuperacion limiteSolicitudesRecuperacion;

    @BeforeEach
    void setUp() throws Exception {
        when(emprendimientoService.actualizarEmprendimiento(eq(3), any()))
                .thenReturn(new com.example.eureka.entrepreneurship.infrastructure.dto.shared.EmprendimientoResponseDTO());
        Emprendimientos deSiete = emprendimientoDe(7);
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(deSiete));
        SolicitudAprobacion solicitud = new SolicitudAprobacion();
        solicitud.setId(40);
        solicitud.setEmprendimiento(deSiete);
        when(solicitudAprobacionRepository.findById(40)).thenReturn(Optional.of(solicitud));
    }

    // ---------------------------------------------------------------- 1. PUT /v1/emprendimientos/{id}

    @Test
    void elDuenoYUnAdministradorPuedenEditarElEmprendimiento() throws Exception {
        mockMvc.perform(editar(3).with(como(7, "EMPRENDEDOR"))).andExpect(status().isOk());
        mockMvc.perform(editar(3).with(como(2, "ADMINISTRADOR"))).andExpect(status().isOk());
    }

    @Test
    void otroEmprendedorNoPuedeEditarElEmprendimiento() throws Exception {
        mockMvc.perform(editar(3).with(como(9, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        verify(emprendimientoService, never()).actualizarEmprendimiento(anyInt(), any());
    }

    @Test
    void verElDetalleCompletoEsSoloParaElDuenoOElAdministrador() throws Exception {
        mockMvc.perform(get("/v1/emprendimientos/3").with(como(7, "EMPRENDEDOR"))).andExpect(status().isOk());
        mockMvc.perform(get("/v1/emprendimientos/3").with(como(2, "ADMINISTRADOR"))).andExpect(status().isOk());
        mockMvc.perform(get("/v1/emprendimientos/3").with(como(9, "EMPRENDEDOR"))).andExpect(status().isForbidden());
    }

    @Test
    void enviarAAprobacionUnEmprendimientoAjenoDevuelve403() throws Exception {
        mockMvc.perform(post("/v1/emprendimientos/3/enviar-aprobacion").with(como(9, "EMPRENDEDOR")))
                .andExpect(status().isForbidden());
        verify(emprendimientoService, never()).enviarParaAprobacion(any(), any());
    }

    // ---------------------------------------------------------------- 2. POST /v1/emprendimientos

    @Test
    void crearUnEmprendimientoUsaElUsuarioDelTokenYNoElDelCuerpo() throws Exception {
        when(emprendimientoService.estructuraEmprendimiento(any())).thenReturn(50);

        mockMvc.perform(multipart("/v1/emprendimientos").file(data()).with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isCreated());

        ArgumentCaptor<EmprendimientoRequestDTO> captor = ArgumentCaptor.forClass(EmprendimientoRequestDTO.class);
        verify(emprendimientoService).estructuraEmprendimiento(captor.capture());
        assertThat(captor.getValue().getUsuarioId()).isEqualTo(7);
    }

    @Test
    void crearUnEmprendimientoSinSesionDevuelve401() throws Exception {
        // La ruta es pública (GET de la vitrina), pero crear exige saber quién es el dueño
        mockMvc.perform(multipart("/v1/emprendimientos").file(data()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
        verify(emprendimientoService, never()).estructuraEmprendimiento(any());
    }

    /** La seguridad rechaza antes de leer el multipart: aunque el cuerpo esté mal formado, 401 y no 400 */
    @Test
    void crearSinSesionConUnCuerpoMalFormadoTambienDevuelve401() throws Exception {
        mockMvc.perform(multipart("/v1/emprendimientos")
                        .file(new MockMultipartFile("data", "", "application/json", "{no es json".getBytes())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
        mockMvc.perform(post("/v1/emprendimientos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void laVitrinaSigueSiendoPublicaParaLeer() throws Exception {
        when(emprendimientoService.obtenerEmprendimientosFiltrado(any(), any(), any(), any(), any(), any()))
                .thenReturn(org.springframework.data.domain.Page.empty());

        mockMvc.perform(get("/v1/emprendimientos")).andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- 3. solicitudes del emprendedor

    @Test
    void laVistaDelEmprendedorEsDelDuenoODelAdministrador() throws Exception {
        mockMvc.perform(get("/v1/solicitudes/emprendimiento/3/mi-vista").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v1/solicitudes/emprendimiento/3/mi-vista").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v1/solicitudes/emprendimiento/3/mi-vista").with(como(9, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
    }

    @Test
    void unaVistaDeUnEmprendimientoInexistenteDevuelve404() throws Exception {
        mockMvc.perform(get("/v1/solicitudes/emprendimiento/99/mi-vista").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isNotFound());
    }

    @Test
    void proponerOReenviarSobreUnEmprendimientoAjenoDevuelve403() throws Exception {
        mockMvc.perform(post("/v1/solicitudes/emprendimiento/3/propuesta").with(como(9, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/v1/solicitudes/emprendimiento/3/enviar").with(como(9, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/v1/solicitudes/40/modificar-reenviar").with(como(9, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        verify(solicitudAprobacionService, never()).modificarYReenviar(any(), any(), any());
    }

    @Test
    void elDuenoReenviaSuSolicitud() throws Exception {
        mockMvc.perform(put("/v1/solicitudes/40/modificar-reenviar").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        verify(solicitudAprobacionService).modificarYReenviar(eq(40), any(), any());
    }

    // ---------------------------------------------------------------- 4. notificaciones

    @Test
    void sinUsuarioIdSeConsultanLasPropias() throws Exception {
        when(notificacionService.contarNoLeidas(7)).thenReturn(3);

        mockMvc.perform(get("/v1/notificacion/contar-no-leidas").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v1/notificacion/no-leidas?usuarioId=7").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isOk());

        verify(notificacionService).contarNoLeidas(7);
        verify(notificacionService).obtenerNoLeidas(7);
    }

    @Test
    void unEmprendedorNoConsultaLasNotificacionesDeOtroPeroUnAdministradorSi() throws Exception {
        mockMvc.perform(get("/v1/notificacion/ultimas?usuarioId=9").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        verify(notificacionService, never()).obtenerUltimas(9);

        mockMvc.perform(get("/v1/notificacion/ultimas?usuarioId=9").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isOk());
        verify(notificacionService).obtenerUltimas(9);
    }

    @Test
    void marcarOEliminarLasDeOtroUsuarioDevuelve403InclusoParaUnAdministrador() throws Exception {
        mockMvc.perform(put("/v1/notificacion/marcar-leida?usuarioId=9&notificacionId=5").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/v1/notificacion/marcar-todas-leidas?usuarioId=9").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/v1/notificacion?usuarioId=9&notificacionId=5").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden());

        verify(notificacionService, never()).marcarComoLeida(any(), any());
        verify(notificacionService, never()).marcarTodasComoLeidas(any());
        verify(notificacionService, never()).eliminar(any(), any());
    }

    @Test
    void marcarComoLeidaUsaElUsuarioDelTokenConOSinUsuarioId() throws Exception {
        mockMvc.perform(put("/v1/notificacion/marcar-leida?usuarioId=7&notificacionId=5").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isOk());
        mockMvc.perform(put("/v1/notificacion/marcar-leida?notificacionId=6").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isOk());

        verify(notificacionService).marcarComoLeida(5, 7);
        verify(notificacionService).marcarComoLeida(6, 7);
    }

    @Test
    void unaNotificacionPorIdSeBuscaConElUsuarioYElRolDelToken() throws Exception {
        when(notificacionService.obtenerNotificacionDeUsuario(5, 9, false))
                .thenThrow(new AccesoDenegadoException("No tienes permiso para ver esta notificación"));

        mockMvc.perform(get("/v1/notificacion/5").with(como(9, "EMPRENDEDOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/notificacion/5").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isOk());
        verify(notificacionService).obtenerNotificacionDeUsuario(5, 2, true);
    }

    @Test
    void crearNotificacionesALaManoYLimpiarLasAntiguasEsSoloParaAdministradores() throws Exception {
        String cuerpo = "{\"usuarioId\":9,\"codigoTipo\":\"SOLICITUD_APROBADA\"}";
        mockMvc.perform(post("/v1/notificacion").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/v1/notificacion/limpiar-antiguas?diasAntiguedad=1").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden());
        verify(notificacionService, never()).crearNotificacion(any(), any(), any(), any(), any(), any());
        verify(notificacionService, never()).limpiarNotificacionesAntiguas(anyInt());

        mockMvc.perform(post("/v1/notificacion").with(como(2, "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated());
        mockMvc.perform(put("/v1/notificacion/limpiar-antiguas?diasAntiguedad=30").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- 5. CRUD heredado

    @Test
    void elCrudHeredadoDeSolicitudesEsSoloParaAdministradores() throws Exception {
        mockMvc.perform(get("/solicitudes-emprendimiento").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/solicitudes-emprendimiento").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"usuarioId\":9}"))
                .andExpect(status().isForbidden());
        verify(solicitudEmprendimientoService, never()).crear(any());

        when(solicitudEmprendimientoService.obtenerTodos()).thenReturn(List.of());
        mockMvc.perform(get("/solicitudes-emprendimiento").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- utilidades

    private static MockHttpServletRequestBuilder editar(int id) {
        return multipart("/v1/emprendimientos/" + id).file(data()).with(request -> {
            request.setMethod("PUT");
            return request;
        });
    }

    private static MockMultipartFile data() {
        return new MockMultipartFile("data", "", "application/json", DATA.getBytes());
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
