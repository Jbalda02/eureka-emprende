package com.example.eureka.perfil.infrastructure.controller;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.auth.domain.Roles;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.perfil.domain.model.TipoCatalogo;
import com.example.eureka.perfil.infrastructure.dto.request.ActualizarPerfilRequestDTO;
import com.example.eureka.perfil.infrastructure.dto.response.CatalogosPerfilDTO;
import com.example.eureka.perfil.infrastructure.dto.response.ElementoCatalogoDTO;
import com.example.eureka.perfil.infrastructure.dto.response.FotoPerfilDTO;
import com.example.eureka.perfil.infrastructure.dto.response.PerfilUsuarioResponseDTO;
import com.example.eureka.perfil.port.in.CatalogoPerfilService;
import com.example.eureka.perfil.port.in.FotoPerfilService;
import com.example.eureka.perfil.port.in.PerfilService;
import com.example.eureka.shared.config.WebSecurityConfig;
import com.example.eureka.shared.config.security.JwtAuthenticationEntryPoint;
import com.example.eureka.shared.config.security.JwtRequestFilter;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import com.example.eureka.shared.util.CustomUserDetails;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static com.example.eureka.soporte.SesionesDePrueba.como;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Perfil, foto y catálogos con la cadena de seguridad real (RNF-03): sin sesión 401, rol insuficiente
 * 403, datos inválidos 400, todo con el cuerpo uniforme. Los servicios están simulados.
 */
@WebMvcTest(controllers = {PerfilController.class, CatalogoPerfilController.class})
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class})
class PerfilYCatalogosSeguridadTest {

    private static final String PERFIL_VALIDO = "{\"nombre\":\"Ana\",\"apellido\":\"Pérez\",\"genero\":\"Femenino\","
            + "\"correo\":\"ana@uees.edu.ec\",\"fechaNacimiento\":\"2001-05-10T05:00:00.000Z\","
            + "\"sectorId\":11,\"etapaId\":2,\"objetivoId\":1,\"fechaInicioActividades\":\"2024-03-01\","
            + "\"tamanoEquipo\":3,\"ciudadId\":33}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PerfilService perfilService;
    @MockitoBean
    private FotoPerfilService fotoPerfilService;
    @MockitoBean
    private CatalogoPerfilService catalogoPerfilService;
    @MockitoBean
    private JwtUserDetailsService jwtUserDetailsService;
    @MockitoBean
    private JwtTokenUtil jwtTokenUtil;
    @MockitoBean
    private InvalidacionSesiones invalidacionSesiones;
    @MockitoBean
    private LimiteSolicitudesRecuperacion limiteSolicitudesRecuperacion;

    // ---------------------------------------------------------------- perfil

    @Test
    void sinSesionElPerfilDevuelve401() throws Exception {
        mockMvc.perform(get("/v1/usuarios/perfil"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
        mockMvc.perform(multipart("/v1/usuarios/perfil/foto").file(fotoJpeg()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elPerfilPropioSeObtieneDelUsuarioDelToken() throws Exception {
        PerfilUsuarioResponseDTO dto = new PerfilUsuarioResponseDTO();
        dto.setId(7);
        dto.setNombre("Ana");
        when(perfilService.obtener(7)).thenReturn(dto);

        mockMvc.perform(get("/v1/usuarios/perfil").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.perfilEmprendedor").isEmpty())
                // jwtToken solo aparece si cambió el correo
                .andExpect(jsonPath("$.jwtToken").doesNotExist());
    }

    @Test
    void guardarUnPerfilValidoLlamaAlServicioConElUsuarioDelToken() throws Exception {
        when(perfilService.actualizar(eq(7), any(), any())).thenReturn(new PerfilUsuarioResponseDTO());

        mockMvc.perform(put("/v1/usuarios/perfil").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(PERFIL_VALIDO))
                .andExpect(status().isOk());

        verify(perfilService).actualizar(eq(7), any(ActualizarPerfilRequestDTO.class), any());
    }

    @Test
    void unPerfilInvalidoDevuelve400DatosInvalidosSinLlamarAlServicio() throws Exception {
        mockMvc.perform(put("/v1/usuarios/perfil").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL_VALIDO.replace("\"tamanoEquipo\":3", "\"tamanoEquipo\":1001")
                                .replace("\"genero\":\"Femenino\"", "\"genero\":\"Otro\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.message").value(containsString("El tamaño del equipo debe ser como máximo 1000")))
                .andExpect(jsonPath("$.message").value(containsString("El género debe ser Masculino o Femenino")))
                // Cada error con su campo, en orden alfabético de campo (para asignarlo al control del formulario)
                .andExpect(jsonPath("$.errores.length()").value(2))
                .andExpect(jsonPath("$.errores[0].campo").value("genero"))
                .andExpect(jsonPath("$.errores[0].mensaje").value("El género debe ser Masculino o Femenino"))
                .andExpect(jsonPath("$.errores[1].campo").value("tamanoEquipo"))
                .andExpect(jsonPath("$.errores[1].mensaje").value("El tamaño del equipo debe ser como máximo 1000"));

        verify(perfilService, never()).actualizar(any(), any(), any());
    }

    @Test
    void unaFechaMalEscritaIndicaElCampoEnErrores() throws Exception {
        mockMvc.perform(put("/v1/usuarios/perfil").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL_VALIDO.replace("\"2024-03-01\"", "\"01/03/2024\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.errores[0].campo").value("fechaInicioActividades"));
    }

    @Test
    void laFechaDeNacimientoSinHoraSeRechazaYConLaDelGetSeAcepta() throws Exception {
        when(perfilService.actualizar(eq(7), any(), any())).thenReturn(new PerfilUsuarioResponseDTO());

        mockMvc.perform(put("/v1/usuarios/perfil").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL_VALIDO.replace("\"2001-05-10T05:00:00.000Z\"", "\"2001-05-10\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("fechaNacimiento"));
        mockMvc.perform(put("/v1/usuarios/perfil").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL_VALIDO.replace("\"2001-05-10T05:00:00.000Z\"", "\"2001-05-10T00:00:00\"")))
                .andExpect(status().isOk());
        mockMvc.perform(put("/v1/usuarios/perfil").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL_VALIDO.replace("\"fechaNacimiento\":\"2001-05-10T05:00:00.000Z\",", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("fechaNacimiento"))
                .andExpect(jsonPath("$.errores[0].mensaje").value("La fecha de nacimiento es obligatoria"));
    }

    @Test
    void unaReglaDeFechaMinimaDelServicioTambienIndicaElCampo() throws Exception {
        when(perfilService.actualizar(eq(7), any(), any())).thenThrow(new com.example.eureka.shared.exception.DatosInvalidosException(
                "fechaInicioActividades", "La fecha de inicio de actividades no puede ser anterior a 1900-01-01"));

        mockMvc.perform(put("/v1/usuarios/perfil").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(PERFIL_VALIDO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.errores[0].campo").value("fechaInicioActividades"))
                .andExpect(jsonPath("$.errores[0].mensaje")
                        .value("La fecha de inicio de actividades no puede ser anterior a 1900-01-01"));
    }

    @Test
    void losErroresQueNoSonDeValidacionNoTraenElCampoErrores() throws Exception {
        mockMvc.perform(get("/v1/catalogos/paises").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errores").doesNotExist());
    }

    @Test
    void unAccesoDenegadoDelServicioDevuelve403ConElCuerpoUniforme() throws Exception {
        when(perfilService.actualizar(eq(2), any(), any())).thenThrow(
                new com.example.eureka.shared.exception.AccesoDenegadoException(
                        "Solo los emprendedores pueden registrar atributos de emprendedor"));

        mockMvc.perform(put("/v1/usuarios/perfil").with(como(2, "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(PERFIL_VALIDO))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"))
                .andExpect(jsonPath("$.error").doesNotExist());
    }

    // ---------------------------------------------------------------- foto

    @Test
    void cargarLaFotoDevuelveLasUrlsFirmadas() throws Exception {
        when(fotoPerfilService.cargar(eq(7), any())).thenReturn(
                new FotoPerfilDTO("https://api/firmada/foto", "https://api/firmada/mini", null, null));

        mockMvc.perform(multipart("/v1/usuarios/perfil/foto").file(fotoJpeg()).with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fotoUrl").value("https://api/firmada/foto"))
                .andExpect(jsonPath("$.fotoMiniaturaUrl").value("https://api/firmada/mini"));
    }

    @Test
    void unaFotoDemasiadoGrandeDevuelve413() throws Exception {
        when(fotoPerfilService.cargar(eq(7), any())).thenThrow(new BusinessException(HttpStatus.PAYLOAD_TOO_LARGE,
                CodigoError.ARCHIVO_DEMASIADO_GRANDE, "La foto supera el tamaño máximo de 10 MB"));

        mockMvc.perform(multipart("/v1/usuarios/perfil/foto").file(fotoJpeg()).with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.codigo").value("ARCHIVO_DEMASIADO_GRANDE"));
    }

    @Test
    void sinLaParteFotoDevuelve400() throws Exception {
        mockMvc.perform(multipart("/v1/usuarios/perfil/foto")
                        .file(new MockMultipartFile("otra", "x.jpg", "image/jpeg", new byte[]{1}))
                        .with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.message").value("Falta la parte obligatoria 'foto'"));
    }

    @Test
    void eliminarLaFotoDevuelve204() throws Exception {
        mockMvc.perform(delete("/v1/usuarios/perfil/foto").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isNoContent());
        verify(fotoPerfilService).eliminar(7);
    }

    // ---------------------------------------------------------------- catálogos

    @Test
    void unEmprendedorPuedeLeerLosCatalogos() throws Exception {
        when(catalogoPerfilService.listarParaFormulario()).thenReturn(new CatalogosPerfilDTO(
                List.of(new ElementoCatalogoDTO(11, "Tecnología y software", null, 11, true)), List.of(), List.of()));
        when(catalogoPerfilService.listar(TipoCatalogo.ETAPAS, false)).thenReturn(List.of());

        mockMvc.perform(get("/v1/catalogos/perfil-emprendedor").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sectores[0].nombre").value("Tecnología y software"));
        mockMvc.perform(get("/v1/catalogos/etapas").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isOk());
    }

    @Test
    void sinSesionLosCatalogosDevuelven401() throws Exception {
        mockMvc.perform(get("/v1/catalogos/sectores"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    void unEmprendedorNoPuedeCrearEditarNiBorrarCatalogos() throws Exception {
        String cuerpo = "{\"nombre\":\"Nuevo\"}";
        mockMvc.perform(post("/v1/catalogos/sectores").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        mockMvc.perform(put("/v1/catalogos/sectores/1").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/v1/catalogos/sectores/1").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/v1/catalogos/sectores?incluirInactivos=true").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isForbidden());

        verify(catalogoPerfilService, never()).crear(any(), any());
        verify(catalogoPerfilService, never()).eliminar(any(), any());
        verify(catalogoPerfilService, never()).listar(any(), eq(true));
    }

    @Test
    void unAdministradorCreaCon201YBorraCon204() throws Exception {
        when(catalogoPerfilService.crear(eq(TipoCatalogo.OBJETIVOS), any()))
                .thenReturn(new ElementoCatalogoDTO(30, "Exportar", null, 0, true));

        mockMvc.perform(post("/v1/catalogos/objetivos").with(como(2, "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Exportar\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(30));
        mockMvc.perform(delete("/v1/catalogos/objetivos/30").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isNoContent());
        verify(catalogoPerfilService).eliminar(TipoCatalogo.OBJETIVOS, 30);
    }

    @Test
    void unCatalogoSinNombreDevuelve400YUnTipoDesconocido404() throws Exception {
        mockMvc.perform(post("/v1/catalogos/sectores").with(como(2, "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"  \",\"orden\":10000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.message").value(containsString("El nombre es obligatorio")))
                .andExpect(jsonPath("$.message").value(containsString("El orden debe ser como máximo 9999")));
        mockMvc.perform(get("/v1/catalogos/paises").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"));
    }

    // ---------------------------------------------------------------- utilidades

    private static MockMultipartFile fotoJpeg() {
        return new MockMultipartFile("foto", "foto.jpg", "image/jpeg", new byte[]{1, 2, 3});
    }
}
