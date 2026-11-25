package com.example.eureka.shared.exception;

import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Un caso por cada código del catálogo de docs/api/errores.md, con el cuerpo uniforme
 * {status, codigo, message, timestamp} y sin detalles internos.
 */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ControladorDePrueba())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private ResultActions esperar(ResultActions resultado, int status, String codigo, String mensaje) throws Exception {
        return resultado
                .andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.codigo").value(codigo))
                .andExpect(jsonPath("$.message").value(mensaje))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.details").doesNotExist());
    }

    // ------------------------------------------------------------------ 400

    @Test
    void unaBusinessExceptionSinEstadoEs400() throws Exception {
        esperar(mockMvc.perform(get("/prueba/negocio")), 400, "SOLICITUD_INVALIDA", "La fecha del evento debe ser futura");
    }

    @Test
    void laBeanValidationEs400ConLosMensajesDeCadaCampo() throws Exception {
        esperar(mockMvc.perform(post("/prueba/validacion").contentType(MediaType.APPLICATION_JSON).content("{}")),
                400, "DATOS_INVALIDOS", "El nombre es obligatorio");
    }

    @Test
    void unJsonMalFormadoEs400() throws Exception {
        esperar(mockMvc.perform(post("/prueba/validacion").contentType(MediaType.APPLICATION_JSON).content("{no es json")),
                400, "DATOS_INVALIDOS", "El cuerpo de la solicitud no es un JSON válido");
    }

    @Test
    void unValorDeTipoIncorrectoEnElJsonIndicaElCampo() throws Exception {
        esperar(mockMvc.perform(post("/prueba/validacion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"x\",\"edad\":\"muchos\"}")),
                400, "DATOS_INVALIDOS", "El campo 'edad' tiene un valor o formato inválido");
    }

    @Test
    void unParametroDeTipoIncorrectoEs400() throws Exception {
        esperar(mockMvc.perform(get("/prueba/numero/abc")), 400, "DATOS_INVALIDOS",
                "El parámetro 'id' tiene un valor inválido");
    }

    @Test
    void unParametroObligatorioFaltanteEs400() throws Exception {
        esperar(mockMvc.perform(get("/prueba/parametro")), 400, "DATOS_INVALIDOS",
                "Falta el parámetro obligatorio 'pagina'");
    }

    @Test
    void unIllegalArgumentExceptionDeLaAplicacionEs400ConSuMensaje() throws Exception {
        esperar(mockMvc.perform(get("/prueba/argumento").param("mensaje", "El archivo está vacío")),
                400, "SOLICITUD_INVALIDA", "El archivo está vacío");
    }

    @Test
    void unMensajeTecnicoNoLlegaAlCliente() throws Exception {
        esperar(mockMvc.perform(get("/prueba/argumento")
                        .param("mensaje", "No enum constant com.example.eureka.shared.enums.Genero.OTRO")),
                400, "SOLICITUD_INVALIDA", GlobalExceptionHandler.MENSAJE_SOLICITUD_INVALIDA);
    }

    // ------------------------------------------------------------------ 401

    @Test
    void lasCredencialesInvalidasSon401() throws Exception {
        esperar(mockMvc.perform(get("/prueba/credenciales")), 401, "CREDENCIALES_INVALIDAS",
                GlobalExceptionHandler.MENSAJE_CREDENCIALES);
    }

    @Test
    void otraFallaDeAutenticacionEs401NoAutenticado() throws Exception {
        esperar(mockMvc.perform(get("/prueba/sin-autenticacion")), 401, "NO_AUTENTICADO",
                GlobalExceptionHandler.MENSAJE_NO_AUTENTICADO);
    }

    @Test
    void noAutenticadoExceptionEs401() throws Exception {
        esperar(mockMvc.perform(get("/prueba/sin-sesion")), 401, "NO_AUTENTICADO", "Usuario no autenticado");
    }

    // ------------------------------------------------------------------ 403

    @Test
    void unRecursoAjenoEs403() throws Exception {
        esperar(mockMvc.perform(get("/prueba/ajeno")), 403, "ACCESO_DENEGADO",
                "No tienes permiso para modificar esta notificación");
    }

    @Test
    void elRolIncorrectoDePreAuthorizeEs403ConMensajeEnEspanol() throws Exception {
        esperar(mockMvc.perform(get("/prueba/rol")), 403, "ACCESO_DENEGADO",
                GlobalExceptionHandler.MENSAJE_ACCESO_DENEGADO);
    }

    // ------------------------------------------------------------------ 404

    @Test
    void unRecursoNoEncontradoEs404() throws Exception {
        esperar(mockMvc.perform(get("/prueba/no-encontrado")), 404, "RECURSO_NO_ENCONTRADO", "Evento no encontrado");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "No existe una provincia con el ID: 9|No existe una provincia con el ID: 9",
            "Unable to find com.example.eureka.event.domain.model.Eventos with id 9|El recurso solicitado no existe"
    })
    void entityNotFoundEs404SinFiltrarNombresDeClase(String mensaje, String esperado) throws Exception {
        esperar(mockMvc.perform(get("/prueba/entidad").param("mensaje", mensaje)), 404, "RECURSO_NO_ENCONTRADO", esperado);
    }

    @Test
    void unOptionalVacioEs404() throws Exception {
        esperar(mockMvc.perform(get("/prueba/opcional")), 404, "RECURSO_NO_ENCONTRADO",
                GlobalExceptionHandler.MENSAJE_NO_ENCONTRADO);
    }

    @Test
    void responseStatusExceptionConservaSuEstadoYSuMotivo() throws Exception {
        esperar(mockMvc.perform(get("/prueba/estado")), 404, "RECURSO_NO_ENCONTRADO",
                "No se encontró la opción con id: 3");
    }

    // ------------------------------------------------------------------ otros 4xx de Spring MVC

    @Test
    void unMetodoNoPermitidoEs405() throws Exception {
        esperar(mockMvc.perform(post("/prueba/negocio")), 405, "METODO_NO_PERMITIDO",
                "El método HTTP no está permitido para esta ruta")
                .andExpect(header().exists("Allow"));
    }

    @Test
    void unTipoDeContenidoNoSoportadoEs415() throws Exception {
        esperar(mockMvc.perform(post("/prueba/validacion").contentType(MediaType.TEXT_PLAIN).content("hola")),
                415, "TIPO_CONTENIDO_NO_SOPORTADO", "El tipo de contenido de la solicitud no está soportado");
    }

    @Test
    void unArchivoDemasiadoGrandeEs413() throws Exception {
        esperar(mockMvc.perform(get("/prueba/archivo-grande")), 413, "ARCHIVO_DEMASIADO_GRANDE",
                "El archivo supera el tamaño máximo permitido");
    }

    // ------------------------------------------------------------------ 500

    @Test
    void unaExcepcionInesperadaEs500GenericoSinDetalles() throws Exception {
        esperar(mockMvc.perform(get("/prueba/inesperada")), 500, "ERROR_INTERNO",
                GlobalExceptionHandler.MENSAJE_ERROR_INTERNO)
                .andExpect(content().string(not(containsString("detalle interno"))))
                .andExpect(content().string(not(containsString("IllegalStateException"))));
    }

    @Test
    void unResponseStatusException500TambienOcultaElMotivo() throws Exception {
        esperar(mockMvc.perform(get("/prueba/estado-500")), 500, "ERROR_INTERNO",
                GlobalExceptionHandler.MENSAJE_ERROR_INTERNO);
    }

    @Test
    void unaBusinessExceptionConEstado500NoMuestraSuMensaje() throws Exception {
        esperar(mockMvc.perform(get("/prueba/negocio-500")), 500, "ERROR_INTERNO",
                GlobalExceptionHandler.MENSAJE_ERROR_INTERNO);
    }

    // ------------------------------------------------------------------ controlador de prueba

    record CuerpoDePrueba(@NotBlank(message = "El nombre es obligatorio") String nombre, Integer edad) {
    }

    @RestController
    static class ControladorDePrueba {

        @GetMapping("/prueba/negocio")
        void negocio() {
            throw new BusinessException("La fecha del evento debe ser futura");
        }

        @GetMapping("/prueba/negocio-500")
        void negocio500() {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, null, "detalle interno del servidor");
        }

        @PostMapping("/prueba/validacion")
        void validacion(@Valid @RequestBody CuerpoDePrueba cuerpo) {
        }

        @GetMapping("/prueba/numero/{id}")
        void numero(@PathVariable Integer id) {
        }

        @GetMapping("/prueba/parametro")
        void parametro(@RequestParam Integer pagina) {
        }

        @GetMapping("/prueba/argumento")
        void argumento(@RequestParam String mensaje) {
            throw new IllegalArgumentException(mensaje);
        }

        @GetMapping("/prueba/credenciales")
        void credenciales() {
            throw new BadCredentialsException("Bad credentials");
        }

        @GetMapping("/prueba/sin-autenticacion")
        void sinAutenticacion() {
            throw new InsufficientAuthenticationException("Full authentication is required");
        }

        @GetMapping("/prueba/sin-sesion")
        void sinSesion() {
            throw new NoAutenticadoException("Usuario no autenticado");
        }

        @GetMapping("/prueba/ajeno")
        void ajeno() {
            throw new AccesoDenegadoException("No tienes permiso para modificar esta notificación");
        }

        @GetMapping("/prueba/rol")
        void rol() {
            throw new AccessDeniedException("Access Denied");
        }

        @GetMapping("/prueba/no-encontrado")
        void noEncontrado() {
            throw new RecursoNoEncontradoException("Evento no encontrado");
        }

        @GetMapping("/prueba/entidad")
        void entidad(@RequestParam String mensaje) {
            throw new EntityNotFoundException(mensaje);
        }

        @GetMapping("/prueba/opcional")
        Object opcional() {
            return Optional.empty().orElseThrow();
        }

        @GetMapping("/prueba/estado")
        void estado() {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró la opción con id: 3");
        }

        @GetMapping("/prueba/estado-500")
        void estado500() {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Error al guardar: conexión rechazada");
        }

        @GetMapping("/prueba/archivo-grande")
        void archivoGrande() {
            throw new MaxUploadSizeExceededException(10 * 1024 * 1024);
        }

        @GetMapping("/prueba/inesperada")
        void inesperada() {
            throw new IllegalStateException("detalle interno: conexión a com.example.eureka.Algo rechazada");
        }
    }
}
