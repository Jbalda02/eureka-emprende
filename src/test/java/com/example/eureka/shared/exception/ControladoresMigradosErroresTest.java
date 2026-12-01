package com.example.eureka.shared.exception;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.auth.aplication.services.UsuariosServiceImpl;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.entrepreneurship.aplication.service.AccesoEmprendimientos;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.solicitudes.port.out.ISolicitudAprobacionRepository;
import com.example.eureka.entrepreneurship.infrastructure.controller.EmprendimientoController;
import com.example.eureka.entrepreneurship.infrastructure.controller.MiEmprendimientoController;
import com.example.eureka.entrepreneurship.infrastructure.controller.MultimediaEmprendimientoController;
import com.example.eureka.entrepreneurship.port.in.EmprendimientoService;
import com.example.eureka.entrepreneurship.port.in.MultimediaService;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.roadmap.infrastructure.controller.RoadmapController;
import com.example.eureka.roadmap.port.in.RoadmapService;
import com.example.eureka.shared.config.WebSecurityConfig;
import com.example.eureka.shared.config.security.JwtAuthenticationEntryPoint;
import com.example.eureka.shared.config.security.JwtRequestFilter;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import com.example.eureka.shared.storage.FileStorageService;
import com.example.eureka.shared.storage.SignedUrlService;
import com.example.eureka.shared.storage.controller.FileController;
import com.example.eureka.solicitudes.application.service.SolicitudAprobacionService;
import com.example.eureka.solicitudes.infrastructure.controller.SolicitudAprobacionController;
import com.example.eureka.consentimiento.domain.exception.ConsentimientoRequeridoException;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static com.example.eureka.soporte.SesionesDePrueba.como;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T3.6 (RNF-17, RNF-03): los controladores que antes capturaban las excepciones y respondían
 * {"error": e.getMessage()} con 500 (o 400 para un acceso denegado) ahora usan el cuerpo uniforme con
 * su código real. Ninguna respuesta lleva el campo "error" ni mensajes internos.
 */
@WebMvcTest(controllers = {EmprendimientoController.class, MiEmprendimientoController.class,
        MultimediaEmprendimientoController.class, SolicitudAprobacionController.class, FileController.class,
        RoadmapController.class})
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class,
        AccesoEmprendimientos.class})
class ControladoresMigradosErroresTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmprendimientoService emprendimientoService;
    @MockitoBean
    private UsuariosServiceImpl usuariosServiceImpl;
    @MockitoBean
    private IEmprendimientosRepository emprendimientosRepository;
    @MockitoBean
    private MultimediaService multimediaService;
    @MockitoBean
    private ISolicitudAprobacionRepository solicitudAprobacionRepository;
    @MockitoBean
    private SolicitudAprobacionService solicitudAprobacionService;
    @MockitoBean
    private FileStorageService fileStorageService;
    @MockitoBean
    private SignedUrlService signedUrlService;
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

    // ---------------------------------------------------------------- acceso denegado: 403, no 500 ni 400

    @Test
    void elEmprendimientoDeOtroUsuarioDevuelve403Uniforme() throws Exception {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimientoDe(9)));

        mockMvc.perform(get("/v1/mi-emprendimiento/3/mi-emprendimiento").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"))
                .andExpect(jsonPath("$.message").value("No tienes acceso a este emprendimiento"))
                .andExpect(jsonPath("$.error").doesNotExist());
    }

    @Test
    void elPropioEmprendimientoSeObtiene() throws Exception {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimientoDe(7)));

        mockMvc.perform(get("/v1/mi-emprendimiento/3/mi-emprendimiento").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isOk());
    }

    @Test
    void unAccesoDenegadoDentroDelServicioYaNoSaleComo500() throws Exception {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimientoDe(7)));
        when(emprendimientoService.enviarParaAprobacion(eq(3), any()))
                .thenThrow(new AccesoDenegadoException("No tienes permiso"));

        mockMvc.perform(post("/v1/emprendimientos/3/enviar-aprobacion").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
    }

    @Test
    void lasImagenesDeOtroEmprendimientoNoSePuedenBorrar() throws Exception {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimientoDe(9)));

        mockMvc.perform(delete("/v1/emprendimientos/3/multimedia/5").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        verify(multimediaService, never()).eliminarImagen(any(), any());
    }

    @Test
    void losEndpointsDeAdministracionDeSolicitudesExigenElRol() throws Exception {
        mockMvc.perform(post("/v1/solicitudes/admin/4/aprobar").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        verify(solicitudAprobacionService, never()).aprobarSolicitud(any(), any());
    }

    // ---------------------------------------------------------------- errores con su código real

    @Test
    void aprobarUnaSolicitudInexistenteDevuelve404ConMessage() throws Exception {
        org.mockito.Mockito.doThrow(new EntityNotFoundException("Solicitud no encontrada"))
                .when(solicitudAprobacionService).aprobarSolicitud(eq(4), any());

        mockMvc.perform(post("/v1/solicitudes/admin/4/aprobar").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"))
                .andExpect(jsonPath("$.message").value("Solicitud no encontrada"))
                .andExpect(jsonPath("$.error").doesNotExist());
    }

    @Test
    void rechazarSinMotivoDevuelve400DatosInvalidos() throws Exception {
        mockMvc.perform(post("/v1/solicitudes/admin/4/rechazar").with(como(2, "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.message").value("Debe proporcionar un motivo de rechazo"));
    }

    @Test
    void unaReglaDeNegocioDeSolicitudesDevuelve400() throws Exception {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimientoDe(7)));
        when(solicitudAprobacionService.crearSolicitud(eq(3), any(), any()))
                .thenThrow(new BusinessException("Ya existe una solicitud activa para este emprendimiento"));

        mockMvc.perform(post("/v1/solicitudes/emprendimiento/3/enviar").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_INVALIDA"))
                .andExpect(jsonPath("$.message").value("Ya existe una solicitud activa para este emprendimiento"));
    }

    @Test
    void unErrorInesperadoNoFiltraElMensajeInterno() throws Exception {
        when(emprendimientoService.obtenerEmprendimientosPorCategoria(5))
                .thenThrow(new IllegalStateException("org.postgresql.util.PSQLException: relation x"));

        mockMvc.perform(get("/v1/emprendimientos/categoria/5").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("ERROR_INTERNO"))
                .andExpect(jsonPath("$.message").value("Ha ocurrido un error interno. Intenta nuevamente más tarde."));
    }

    @Test
    void unaParteDataMalFormadaDevuelve400() throws Exception {
        mockMvc.perform(multipart("/v1/emprendimientos")
                        .file(new MockMultipartFile("data", "", "text/plain", "{no es json".getBytes()))
                        .with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.message").value("La parte 'data' no es un JSON válido"));
    }

    // ---------------------------------------------------------------- FileController

    @Test
    void subirUnArchivoInvalidoDevuelve400ConElCuerpoUniforme() throws Exception {
        when(fileStorageService.uploadFile(any())).thenThrow(new IllegalArgumentException("El archivo está vacío"));

        mockMvc.perform(multipart("/api/files/upload")
                        .file(new MockMultipartFile("file", "a.txt", "text/plain", new byte[0]))
                        .with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_INVALIDA"))
                .andExpect(jsonPath("$.message").value("El archivo está vacío"));
    }

    @Test
    void unaFotoDePerfilNoSeSirvePorLaRutaPublica() throws Exception {
        mockMvc.perform(get("/api/files/view/privado-123e4567-e89b-12d3-a456-426614174000.jpg"))
                .andExpect(status().isNotFound());
        verify(fileStorageService, never()).loadFile(any());
    }

    /** En Windows "PRIVADO-x.jpg" abre el mismo archivo que "privado-x.jpg": el prefijo no distingue mayúsculas */
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"PRIVADO-123e4567.jpg", "Privado-123e4567.jpg", "pRiVaDo-123e4567.jpg"})
    void unaFotoDePerfilConOtrasMayusculasTampocoSeSirvePorLaRutaPublica(String clave) throws Exception {
        mockMvc.perform(get("/api/files/view/" + clave)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/files/signed-url/" + clave).with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden());
        verify(fileStorageService, never()).loadFile(any());
    }

    @Test
    void unArchivoPublicoSiSeSirvePorLaRutaPublica() throws Exception {
        when(fileStorageService.loadFile("logo-123.png")).thenReturn(Optional.of(
                new org.springframework.core.io.ByteArrayResource(new byte[]{1, 2, 3})));

        mockMvc.perform(get("/api/files/view/logo-123.png")).andExpect(status().isOk());
    }

    @Test
    void unEmprendedorNoPuedeFirmarNiBorrarArchivosPrivados() throws Exception {
        mockMvc.perform(get("/api/files/signed-url/privado-abc.jpg").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        mockMvc.perform(delete("/api/files/cualquiera.jpg").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden());
        verify(fileStorageService, never()).deleteFile(any());
    }

    // ---------------------------------------------------------------- roadmap (IA)

    @Test
    void generarElRoadmapSinConsentimientoDevuelve403ConsentimientoRequerido() throws Exception {
        when(roadmapService.obtenerOGenerar(3)).thenThrow(new ConsentimientoRequeridoException());

        mockMvc.perform(post("/v1/roadmap/save").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"idEmprendimiento\":3}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("CONSENTIMIENTO_REQUERIDO"));
    }

    @Test
    void regenerarElRoadmapSinConsentimientoDevuelve403ConsentimientoRequerido() throws Exception {
        when(roadmapService.regenerar(3)).thenThrow(new ConsentimientoRequeridoException());

        mockMvc.perform(post("/v1/roadmap/emprendimiento/3/regenerar").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("CONSENTIMIENTO_REQUERIDO"));
    }

    @Test
    void listarTodosLosRoadmapsEsSoloParaAdministradores() throws Exception {
        mockMvc.perform(get("/v1/roadmap").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden());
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
