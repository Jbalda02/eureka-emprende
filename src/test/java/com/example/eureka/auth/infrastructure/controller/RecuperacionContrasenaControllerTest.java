package com.example.eureka.auth.infrastructure.controller;

import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.auth.exception.RecuperacionContrasenaException;
import com.example.eureka.auth.exception.RecuperacionContrasenaException.Motivo;
import com.example.eureka.auth.port.in.RecuperacionContrasenaService;
import com.example.eureka.shared.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.times;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(OutputCaptureExtension.class)
class RecuperacionContrasenaControllerTest {

    private RecuperacionContrasenaService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(RecuperacionContrasenaService.class);
        // Los valores por defecto de application.properties: 3 por correo y 10 por IP cada 15 minutos
        LimiteSolicitudesRecuperacion limite =
                new LimiteSolicitudesRecuperacion(Clock.systemUTC(), 3, 10, Duration.ofMinutes(15), 10_000);
        // El controlador ya no tiene manejadores propios: sus errores los resuelve el manejador global
        mockMvc = MockMvcBuilders.standaloneSetup(new RecuperacionContrasenaController(service, limite))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void alSuperarElLimitePorCorreoRespondeLoMismoPeroNoEnviaCorreo(CapturedOutput salida) throws Exception {
        for (int i = 0; i < 3; i++) {
            solicitar("ana@uees.edu.ec", "10.0.0.1").andExpect(status().isOk());
        }

        // La cuarta: misma respuesta neutra (no revela nada) y sin llamar al servicio que envía el correo
        solicitar("ana@uees.edu.ec", "10.0.0.2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(RecuperacionContrasenaController.MENSAJE_SOLICITUD));
        // Las mayúsculas no esquivan el límite (los espacios ya los rechaza la validación del correo)
        solicitar("ANA@UEES.edu.ec", "10.0.0.3").andExpect(status().isOk());

        verify(service, times(3)).solicitarRecuperacion(anyString());
        assertThat(salida.getOut()).contains("resultado=limitado");
    }

    @Test
    void alSuperarElLimitePorIpRespondeLoMismoPeroNoEnviaCorreo() throws Exception {
        for (int i = 0; i < 10; i++) {
            solicitar("persona" + i + "@uees.edu.ec", "10.0.0.9").andExpect(status().isOk());
        }

        solicitar("otra@uees.edu.ec", "10.0.0.9")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(RecuperacionContrasenaController.MENSAJE_SOLICITUD));

        verify(service, times(10)).solicitarRecuperacion(anyString());
        verify(service, never()).solicitarRecuperacion("otra@uees.edu.ec");
    }

    @Test
    void elLimiteDeUnCorreoNoAfectaAOtrosCorreos() throws Exception {
        for (int i = 0; i < 4; i++) {
            solicitar("ana@uees.edu.ec", "10.0.0.1");
        }

        solicitar("luis@uees.edu.ec", "10.0.0.1").andExpect(status().isOk());

        verify(service).solicitarRecuperacion("luis@uees.edu.ec");
    }

    private ResultActions solicitar(String correo, String ip) throws Exception {
        return mockMvc.perform(post("/v1/auth/recuperar-contrasena")
                .with(peticion -> {
                    peticion.setRemoteAddr(ip);
                    return peticion;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"" + correo + "\"}"));
    }

    @Test
    void laSolicitudRespondeSiempreElMismoMensajeGenerico() throws Exception {
        mockMvc.perform(post("/v1/auth/recuperar-contrasena")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"cualquiera@uees.edu.ec\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(RecuperacionContrasenaController.MENSAJE_SOLICITUD));

        verify(service).solicitarRecuperacion("cualquiera@uees.edu.ec");
    }

    @Test
    void laSolicitudRespondeElMensajeGenericoAunqueFalleElServicio() throws Exception {
        doThrow(new IllegalStateException("base de datos caída")).when(service).solicitarRecuperacion(anyString());

        mockMvc.perform(post("/v1/auth/recuperar-contrasena")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"ana@uees.edu.ec\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(RecuperacionContrasenaController.MENSAJE_SOLICITUD));
    }

    @Test
    void laSolicitudRechazaUnCorreoMalFormado() throws Exception {
        mockMvc.perform(post("/v1/auth/recuperar-contrasena")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"no-es-un-correo\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.message").value("El correo no tiene un formato válido"));

        verify(service, never()).solicitarRecuperacion(anyString());
    }

    @Test
    void restableceLaContrasenaConUnTokenValido() throws Exception {
        mockMvc.perform(post("/v1/auth/restablecer-contrasena")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"abc\",\"nuevaContrasena\":\"NuevaClave2026\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(RecuperacionContrasenaController.MENSAJE_RESTABLECIDA));

        verify(service).restablecerContrasena("abc", "NuevaClave2026");
    }

    @Test
    void unTokenVencidoDevuelve400ConSuCodigo() throws Exception {
        doThrow(new RecuperacionContrasenaException(Motivo.TOKEN_VENCIDO, "El enlace venció"))
                .when(service).restablecerContrasena(anyString(), anyString());

        mockMvc.perform(post("/v1/auth/restablecer-contrasena")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"abc\",\"nuevaContrasena\":\"NuevaClave2026\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("TOKEN_VENCIDO"))
                .andExpect(jsonPath("$.message").value("El enlace venció"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void faltanDatosDevuelve400() throws Exception {
        mockMvc.perform(post("/v1/auth/restablecer-contrasena")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.message").value(containsString("El token es obligatorio")))
                .andExpect(jsonPath("$.message").value(containsString("La nueva contraseña es obligatoria")));

        verify(service, never()).restablecerContrasena(anyString(), anyString());
    }

    @Test
    void unCuerpoQueNoEsJsonDevuelve400() throws Exception {
        mockMvc.perform(post("/v1/auth/restablecer-contrasena")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("esto no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
    }
}
