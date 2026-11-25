package com.example.eureka.entrepreneurship.infrastructure.controller;

import com.example.eureka.auth.aplication.services.UsuariosServiceImpl;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.entrepreneurship.aplication.service.MetricasEmprendimientoService;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.perfil.infrastructure.dto.response.FotoPerfilDTO;
import com.example.eureka.perfil.port.in.FotoPerfilService;
import com.example.eureka.shared.util.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import java.util.List;
import com.example.eureka.entrepreneurship.aplication.service.EmprendimientoServiceImpl;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.shared.exception.GlobalExceptionHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.Optional;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Regresión del bug de los 500 con el controlador y el servicio reales: solo los repositorios están
 * simulados. Un id inexistente debe dar 404 y un id que no es número, 400; un fallo de la base, 500
 * sin detalles internos.
 */
class EmprendimientoPublicoErroresTest {

    private IEmprendimientosRepository emprendimientos;
    private FotoPerfilService fotos;
    private MetricasEmprendimientoService metricas;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() throws Exception {
        emprendimientos = mock(IEmprendimientosRepository.class);
        fotos = mock(FotoPerfilService.class);
        metricas = mock(MetricasEmprendimientoService.class);
        when(fotos.urlsDe(any())).thenReturn(new FotoPerfilDTO("https://api/firmada/foto", "https://api/firmada/mini", null, null));
        EmprendimientoController controller = new EmprendimientoController(
                servicioReal(), mock(UsuariosServiceImpl.class), new ObjectMapper(),
                new com.example.eureka.entrepreneurship.aplication.service.AccesoEmprendimientos(emprendimientos,
                        mock(com.example.eureka.solicitudes.port.out.ISolicitudAprobacionRepository.class)));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void limpiarSesion() {
        SecurityContextHolder.clearContext();
    }

    // ---------------------------------------------------------------- solo PUBLICADO (RNF-17)

    @Test
    void unBorradorNoTieneFichaPublicaParaUnVisitanteNiParaOtroEmprendedor() throws Exception {
        when(emprendimientos.findById(3)).thenReturn(Optional.of(emprendimiento("BORRADOR", true)));

        mockMvc.perform(get("/v1/emprendimientos/3/publico"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"));
        sesion(9, "EMPRENDEDOR");
        mockMvc.perform(get("/v1/emprendimientos/3/publico")).andExpect(status().isNotFound());
        verify(metricas, never()).registrarVistaPublica(any());
    }

    @Test
    void elDuenoYUnAdministradorVenLaVistaPreviaDeUnBorradorSinContarVisita() throws Exception {
        when(emprendimientos.findById(3)).thenReturn(Optional.of(emprendimiento("BORRADOR", true)));

        sesion(7, "EMPRENDEDOR");
        mockMvc.perform(get("/v1/emprendimientos/3/publico")).andExpect(status().isOk())
                .andExpect(jsonPath("$.fotoEmprendedorUrl").doesNotExist());
        sesion(2, "ADMINISTRADOR");
        mockMvc.perform(get("/v1/emprendimientos/3/publico")).andExpect(status().isOk());
        verify(metricas, never()).registrarVistaPublica(any());
    }

    @Test
    void unPublicadoQueNoAceptaDatosPublicosNoMuestraLaFotoDelEmprendedor() throws Exception {
        when(emprendimientos.findById(3)).thenReturn(Optional.of(emprendimiento("PUBLICADO", false)));
        mockMvc.perform(get("/v1/emprendimientos/3/publico")).andExpect(status().isOk())
                .andExpect(jsonPath("$.fotoEmprendedorUrl").doesNotExist())
                .andExpect(jsonPath("$.fotoEmprendedorMiniaturaUrl").doesNotExist());

        when(emprendimientos.findById(3)).thenReturn(Optional.of(emprendimiento("PUBLICADO", null)));
        mockMvc.perform(get("/v1/emprendimientos/3/publico")).andExpect(status().isOk())
                .andExpect(jsonPath("$.fotoEmprendedorUrl").doesNotExist());
        verify(fotos, never()).urlsDe(any());
    }

    @Test
    void unPublicadoQueAceptaDatosPublicosMuestraLaFotoYCuentaLaVisita() throws Exception {
        when(emprendimientos.findById(3)).thenReturn(Optional.of(emprendimiento("PUBLICADO", true)));

        mockMvc.perform(get("/v1/emprendimientos/3/publico")).andExpect(status().isOk())
                .andExpect(jsonPath("$.fotoEmprendedorUrl").value("https://api/firmada/foto"))
                .andExpect(jsonPath("$.fotoEmprendedorMiniaturaUrl").value("https://api/firmada/mini"));
        verify(metricas).registrarVistaPublica(any());
    }

    private static Emprendimientos emprendimiento(String estado, Boolean aceptaDatosPublicos) {
        Usuarios dueno = new Usuarios();
        dueno.setId(7);
        dueno.setNombre("Ana");
        Emprendimientos e = new Emprendimientos();
        e.setId(3);
        e.setNombreComercial("Café Ana");
        e.setEstadoEmprendimiento(estado);
        e.setAceptaDatosPublicos(aceptaDatosPublicos);
        e.setUsuarios(dueno);
        return e;
    }

    private static void sesion(int id, String rol) {
        Usuarios usuario = new Usuarios();
        usuario.setId(id);
        usuario.setActivo(true);
        CustomUserDetails principal = new CustomUserDetails(usuario, List.of(new SimpleGrantedAuthority("ROLE_" + rol)));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @Test
    void unIdInexistenteDevuelve404() throws Exception {
        when(emprendimientos.findById(999999)).thenReturn(Optional.empty());

        mockMvc.perform(get("/v1/emprendimientos/999999/publico"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"))
                .andExpect(jsonPath("$.message").value("Emprendimiento no encontrado con id: 999999"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void unIdQueNoEsNumeroDevuelve400() throws Exception {
        mockMvc.perform(get("/v1/emprendimientos/abc/publico"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.message").value("El parámetro 'id' tiene un valor inválido"));
    }

    @Test
    void unFalloDeLaBaseDevuelve500SinDetallesInternos() throws Exception {
        when(emprendimientos.findById(5)).thenThrow(new DataAccessResourceFailureException(
                "Unable to acquire JDBC Connection; jdbc:postgresql://postgres:5432/eurekaEmprende"));

        mockMvc.perform(get("/v1/emprendimientos/5/publico"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("ERROR_INTERNO"))
                .andExpect(jsonPath("$.message").value("Ha ocurrido un error interno. Intenta nuevamente más tarde."))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(content().string(not(containsString("jdbc"))))
                .andExpect(content().string(not(containsString("Exception"))));
    }

    /**
     * EmprendimientoServiceImpl tiene más de veinte dependencias: se le pasa un mock de cada una y el
     * repositorio de emprendimientos de la prueba
     */
    private EmprendimientoServiceImpl servicioReal() throws Exception {
        Constructor<?> constructor = Arrays.stream(EmprendimientoServiceImpl.class.getConstructors())
                .max((a, b) -> Integer.compare(a.getParameterCount(), b.getParameterCount()))
                .orElseThrow();
        Object[] argumentos = Arrays.stream(constructor.getParameterTypes())
                .map(tipo -> tipo == IEmprendimientosRepository.class ? emprendimientos
                        : tipo == FotoPerfilService.class ? fotos
                        : tipo == MetricasEmprendimientoService.class ? metricas
                        : mock(tipo))
                .toArray();
        return (EmprendimientoServiceImpl) constructor.newInstance(argumentos);
    }
}
