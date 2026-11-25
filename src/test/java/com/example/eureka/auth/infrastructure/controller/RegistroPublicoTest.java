package com.example.eureka.auth.infrastructure.controller;

import com.example.eureka.auth.aplication.services.AuthServiceImpl;
import com.example.eureka.auth.domain.PoliticaContrasena;
import com.example.eureka.auth.domain.Roles;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.auth.port.out.IUserRepository;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.port.in.EmprendimientoService;
import com.example.eureka.entrepreneurship.port.out.IRepresentanteInformacionRepository;
import com.example.eureka.general.port.out.IRolesRepository;
import com.example.eureka.shared.exception.GlobalExceptionHandler;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * POST /v1/auth/register con el controlador y AuthServiceImpl reales; solo los repositorios y el
 * servicio de emprendimientos están simulados (ninguna prueba toca la base real).
 * <ul>
 *   <li>Hallazgo crítico (RNF-03): con "idRol":1 se creaban cuentas ADMINISTRADOR. Ahora el registro
 *       público siempre crea un EMPRENDEDOR.</li>
 *   <li>Hallazgo bajo: con datos incompletos respondía 500; ahora 400 DATOS_INVALIDOS.</li>
 * </ul>
 */
@ExtendWith(OutputCaptureExtension.class)
class RegistroPublicoTest {

    private IUserRepository usuarios;
    private IRolesRepository roles;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        usuarios = mock(IUserRepository.class);
        roles = mock(IRolesRepository.class);
        EmprendimientoService emprendimientos = mock(EmprendimientoService.class);
        when(emprendimientos.crearBorradorEmprendimiento(any(), any())).thenReturn(new Emprendimientos());
        when(usuarios.save(any())).thenAnswer(inv -> {
            Usuarios u = inv.getArgument(0);
            u.setId(50);
            return u;
        });
        when(roles.findByNombre("EMPRENDEDOR")).thenReturn(Optional.of(rol(2, "EMPRENDEDOR")));
        when(roles.findById(1)).thenReturn(Optional.of(rol(1, "ADMINISTRADOR")));
        when(roles.findById(2)).thenReturn(Optional.of(rol(2, "EMPRENDEDOR")));

        AuthServiceImpl servicio = new AuthServiceImpl(usuarios, roles, emprendimientos,
                mock(IRepresentanteInformacionRepository.class));
        AuthController controller = new AuthController(servicio, mock(AuthenticationManager.class),
                mock(JwtTokenUtil.class), mock(UserDetailsService.class), mock(PasswordEncoder.class));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    // ------------------------------------------------------------------ rol (hallazgo crítico)

    @Test
    void conIdRolDeAdministradorCreaUnEmprendedor(CapturedOutput salida) throws Exception {
        registrar(cuerpo("ana@uees.edu.ec", "\"idRol\":1,"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuario.rol.nombre").value("EMPRENDEDOR"));

        assertThat(rolGuardado().getNombre()).isEqualTo("EMPRENDEDOR");
        verify(roles, never()).findById(anyInt());
        assertThat(salida.getOut()).contains("resultado=rol_solicitado_ignorado").contains("idRolSolicitado=1");
    }

    /** Lo que envía hoy el frontend: sigue funcionando igual */
    @Test
    void conIdRolDeEmprendedorCreaUnEmprendedor() throws Exception {
        registrar(cuerpo("ana@uees.edu.ec", "\"idRol\":2,"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Usuario registrado correctamente"))
                .andExpect(jsonPath("$.usuario.contrasena").doesNotExist());

        assertThat(rolGuardado().getNombre()).isEqualTo("EMPRENDEDOR");
    }

    @Test
    void sinIdRolCreaUnEmprendedor() throws Exception {
        registrar(cuerpo("ana@uees.edu.ec", "")).andExpect(status().isCreated());

        assertThat(rolGuardado().getNombre()).isEqualTo("EMPRENDEDOR");
    }

    @Test
    void siNoExisteElRolEmprendedorResponde500SinCrearNada() throws Exception {
        when(roles.findByNombre("EMPRENDEDOR")).thenReturn(Optional.empty());

        registrar(cuerpo("ana@uees.edu.ec", "\"idRol\":1,"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("ERROR_INTERNO"));
        verify(usuarios, never()).save(any());
    }

    // ------------------------------------------------------------------ validación (hallazgo bajo)

    @Test
    void unCuerpoVacioDevuelve400ConLosCamposQueFaltan() throws Exception {
        registrar("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.message").value(containsString("El nombre es obligatorio")))
                .andExpect(jsonPath("$.message").value(containsString("El correo es obligatorio")))
                .andExpect(jsonPath("$.message").value(containsString("La contraseña es obligatoria")))
                .andExpect(jsonPath("$.message").value(containsString("Los datos del emprendimiento son obligatorios")));
        verify(usuarios, never()).save(any());
    }

    @Test
    void faltaUnDatoDelEmprendimientoDevuelve400() throws Exception {
        registrar(cuerpo("ana@uees.edu.ec", "").replace("\"ciudad\":5,", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.message").value("La ciudad del emprendimiento es obligatoria"));
        verify(usuarios, never()).save(any());
    }

    /** La columna no admite nulos: antes el registro sin fecha de nacimiento fallaba con 500 */
    @Test
    void sinFechaDeNacimientoDevuelve400ConElCampoEnErrores() throws Exception {
        registrar(cuerpo("ana@uees.edu.ec", "").replace("\"fechaNacimiento\":\"2001-05-10T00:00:00\",", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.message").value("La fecha de nacimiento es obligatoria"))
                .andExpect(jsonPath("$.errores[0].campo").value("fechaNacimiento"))
                .andExpect(jsonPath("$.errores[0].mensaje").value("La fecha de nacimiento es obligatoria"));
        verify(usuarios, never()).save(any());
    }

    @Test
    void unErrorDeUnCampoAnidadoIndicaSuRutaCompleta() throws Exception {
        registrar(cuerpo("ana@uees.edu.ec", "").replace("\"ciudad\":5,", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("emprendimiento.ciudad"))
                .andExpect(jsonPath("$.errores[0].mensaje").value("La ciudad del emprendimiento es obligatoria"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Otro", "", "M"})
    void unGeneroInvalidoDevuelve400(String genero) throws Exception {
        registrar(cuerpo("ana@uees.edu.ec", "").replace("\"genero\":\"Femenino\"", "\"genero\":\"" + genero + "\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
    }

    @Test
    void unCorreoMalFormadoDevuelve400() throws Exception {
        registrar(cuerpo("no-es-un-correo", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El correo no tiene un formato válido"));
    }

    @Test
    void elGeneroNoDistingueMayusculas() throws Exception {
        registrar(cuerpo("ana@uees.edu.ec", "").replace("\"genero\":\"Femenino\"", "\"genero\":\"femenino\""))
                .andExpect(status().isCreated());
    }

    /** Desde el Sprint 3 el registro usa PoliticaContrasena: el código es CONTRASENA_DEBIL (antes SOLICITUD_INVALIDA) */
    @Test
    void unaContrasenaDeMasDe72BytesDevuelve400() throws Exception {
        registrar(conContrasena("a1" + "ñ".repeat(36)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CONTRASENA_DEBIL"))
                .andExpect(jsonPath("$.message").value(PoliticaContrasena.MENSAJE_DEMASIADO_LARGA));
        verify(usuarios, never()).save(any());
    }

    /** Valores límite de la longitud: 7 caracteres se rechaza, 8 se acepta; 72 bytes se acepta */
    @ParameterizedTest
    @ValueSource(strings = {"Clave12", "abc123", "solo-letras", "12345678"})
    void unaContrasenaQueNoCumpleLaPoliticaDevuelve400ContrasenaDebil(String contrasena) throws Exception {
        registrar(conContrasena(contrasena))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CONTRASENA_DEBIL"))
                .andExpect(jsonPath("$.message").value(PoliticaContrasena.MENSAJE_DEBIL));
        verify(usuarios, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Clave123", "ñandú12á"})
    void unaContrasenaDeOchoCaracteresConLetraYNumeroSeAcepta(String contrasena) throws Exception {
        registrar(conContrasena(contrasena)).andExpect(status().isCreated());
    }

    @Test
    void unaContrasenaDeExactamente72BytesSeAcepta() throws Exception {
        registrar(conContrasena("a1" + "ñ".repeat(35))).andExpect(status().isCreated());
    }

    private static String conContrasena(String contrasena) {
        return cuerpo("ana@uees.edu.ec", "").replace("\"contrasena\":\"Clave2026\"", "\"contrasena\":\"" + contrasena + "\"");
    }

    // ------------------------------------------------------------------ correo

    /** La búsqueda no distingue mayúsculas (UserRepositoryImplTest): ANA@ choca con la cuenta ana@ */
    @Test
    void unCorreoYaUsadoDevuelve400SinCrearNada() throws Exception {
        when(usuarios.findByCorreo("ANA@uees.edu.ec")).thenReturn(new Usuarios());
        registrar(cuerpo("ANA@uees.edu.ec", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_INVALIDA"))
                .andExpect(jsonPath("$.message").value("El correo ANA@uees.edu.ec ya está en uso"));
        verify(usuarios, never()).save(any());
    }

    // ------------------------------------------------------------------ utilidades

    private Roles rolGuardado() {
        ArgumentCaptor<Usuarios> guardado = ArgumentCaptor.forClass(Usuarios.class);
        verify(usuarios).save(guardado.capture());
        return guardado.getValue().getRol();
    }

    private ResultActions registrar(String json) throws Exception {
        return mockMvc.perform(post("/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Como lo envía el formulario de registro del frontend */
    private static String cuerpo(String correo, String idRol) {
        return "{" + idRol
                + "\"nombre\":\"Ana\",\"apellido\":\"Pérez\",\"fechaNacimiento\":\"2001-05-10T00:00:00\","
                + "\"genero\":\"Femenino\",\"contrasena\":\"Clave2026\",\"correo\":\"" + correo + "\","
                + "\"correoUees\":\"ana.perez@uees.edu.ec\",\"identificacion\":\"0912345678\",\"parienteDirecto\":false,"
                + "\"emprendimiento\":{\"nombreComercialEmprendimiento\":\"Café Ana\","
                + "\"fechaCreacion\":\"2025-01-15T00:00:00\",\"ciudad\":5,\"provinia\":1,"
                + "\"estadoEmpredimiento\":true,\"tipoEmprendimientoId\":3,\"datosPublicos\":true}}";
    }

    private static Roles rol(int id, String nombre) {
        Roles rol = new Roles();
        rol.setId(id);
        rol.setNombre(nombre);
        return rol;
    }
}
