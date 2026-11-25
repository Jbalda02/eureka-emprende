package com.example.eureka.auth.infrastructure.controller;

import com.example.eureka.auth.domain.Roles;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.auth.port.in.AuthService;
import com.example.eureka.auth.port.out.IUserRepository;
import com.example.eureka.shared.exception.GlobalExceptionHandler;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Login con la autenticación real de Spring Security (DaoAuthenticationProvider + JwtUserDetailsService
 * + BCrypt) y solo el repositorio simulado. Regresión del bug: las credenciales incorrectas salían como
 * 500 "INVALID_CREDENTIALS". Cubre también el hallazgo de seguridad: un usuario inactivo podía
 * iniciar sesión porque CustomUserDetails.isEnabled() siempre devolvía true.
 */
class AuthControllerTest {

    private static final String CORREO = "ana@uees.edu.ec";
    private static final String CONTRASENA = "Clave2026";
    private static final String MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos";

    private IUserRepository repositorio;
    private MockMvc mockMvc;
    private String hash;

    @BeforeEach
    void setUp() {
        PasswordEncoder encoder = new BCryptPasswordEncoder(4);
        hash = encoder.encode(CONTRASENA);
        repositorio = mock(IUserRepository.class);
        JwtUserDetailsService userDetailsService = new JwtUserDetailsService(repositorio);

        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider();
        proveedor.setUserDetailsService(userDetailsService);
        proveedor.setPasswordEncoder(encoder);

        JwtTokenUtil jwtTokenUtil = new JwtTokenUtil();
        ReflectionTestUtils.setField(jwtTokenUtil, "secret", "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef");

        AuthController controller = new AuthController(mock(AuthService.class), new ProviderManager(proveedor),
                jwtTokenUtil, userDetailsService, encoder);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void conCredencialesCorrectasDevuelveElToken() throws Exception {
        registrarUsuario(true);

        login(CORREO, CONTRASENA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jwtToken").isNotEmpty());
    }

    @Test
    void conContrasenaIncorrectaDevuelve401CredencialesInvalidas() throws Exception {
        registrarUsuario(true);

        esCredencialInvalida(login(CORREO, "OtraClave99"));
    }

    @Test
    void conCorreoInexistenteDevuelveElMismo401() throws Exception {
        esCredencialInvalida(login("nadie@uees.edu.ec", CONTRASENA));
    }

    @Test
    void unUsuarioInactivoNoPuedeIniciarSesionAunqueLaContrasenaSeaCorrecta() throws Exception {
        registrarUsuario(false);

        esCredencialInvalida(login(CORREO, CONTRASENA))
                .andExpect(jsonPath("$.jwtToken").doesNotExist());
    }

    @Test
    void unUsuarioInactivoConContrasenaIncorrectaRecibeLaMismaRespuesta() throws Exception {
        registrarUsuario(false);

        esCredencialInvalida(login(CORREO, "OtraClave99"));
    }

    private void registrarUsuario(boolean activo) {
        Roles rol = new Roles();
        rol.setNombre("EMPRENDEDOR");
        Usuarios usuario = new Usuarios();
        usuario.setId(7);
        usuario.setCorreo(CORREO);
        usuario.setContrasena(hash);
        usuario.setActivo(activo);
        usuario.setRol(rol);
        when(repositorio.obtenerUsuarioCorreo(CORREO)).thenReturn(usuario);
    }

    private ResultActions login(String correo, String contrasena) throws Exception {
        return mockMvc.perform(post("/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + correo + "\",\"password\":\"" + contrasena + "\"}"));
    }

    /** Mismo cuerpo para correo inexistente, contraseña incorrecta o cuenta inactiva: no revela qué cuentas existen */
    private static ResultActions esCredencialInvalida(ResultActions resultado) throws Exception {
        return resultado
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.codigo").value("CREDENCIALES_INVALIDAS"))
                .andExpect(jsonPath("$.message").value(MENSAJE_CREDENCIALES))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }
}
