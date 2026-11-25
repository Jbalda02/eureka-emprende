package com.example.eureka.auth.infrastructure.controller;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.auth.port.in.RecuperacionContrasenaService;
import com.example.eureka.shared.config.WebSecurityConfig;
import com.example.eureka.shared.config.security.JwtAuthenticationEntryPoint;
import com.example.eureka.shared.config.security.JwtRequestFilter;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.shared.util.CustomUserDetails;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Con la cadena de seguridad real: los dos endpoints de recuperación son públicos y el resto sigue
 * exigiendo autenticación.
 */
@WebMvcTest(controllers = RecuperacionContrasenaController.class)
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class})
class RecuperacionContrasenaSeguridadTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RecuperacionContrasenaService recuperacionContrasenaService;

    @MockitoBean
    private JwtUserDetailsService jwtUserDetailsService;

    @MockitoBean
    private JwtTokenUtil jwtTokenUtil;

    @MockitoBean
    private InvalidacionSesiones invalidacionSesiones;

    @MockitoBean
    private LimiteSolicitudesRecuperacion limiteSolicitudesRecuperacion;

    @Test
    void elTokenDeAntesDeRestablecerLaContrasenaDevuelve401NoAutenticado() throws Exception {
        tokenValidoDe(true);
        when(invalidacionSesiones.tokenInvalidado(eq(7), any())).thenReturn(true);

        mockMvc.perform(get("/v1/usuarios/perfil").header(HttpHeaders.AUTHORIZATION, "Bearer firmado"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"))
                .andExpect(jsonPath("$.message").value("Debes iniciar sesión para acceder a este recurso"));
    }

    @Test
    void elTokenDeUnUsuarioBorradoDevuelve401NoAutenticadoNo500() throws Exception {
        when(jwtTokenUtil.getUsernameFromToken("de-borrado")).thenReturn("borrado@uees.edu.ec");
        when(jwtUserDetailsService.loadUserByUsername("borrado@uees.edu.ec"))
                .thenThrow(new UsernameNotFoundException("User not found: borrado@uees.edu.ec"));

        mockMvc.perform(get("/v1/usuarios/perfil").header(HttpHeaders.AUTHORIZATION, "Bearer de-borrado"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"))
                .andExpect(jsonPath("$.message").value("Debes iniciar sesión para acceder a este recurso"))
                .andExpect(content().string(not(containsString("borrado@uees.edu.ec"))));
    }

    @Test
    void solicitarRecuperacionNoExigeSesion() throws Exception {
        mockMvc.perform(post("/v1/auth/recuperar-contrasena")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"ana@uees.edu.ec\"}"))
                .andExpect(status().isOk())
                .andExpect(header().exists(CorrelationIdFilter.CABECERA));
    }

    @Test
    void restablecerContrasenaNoExigeSesion() throws Exception {
        mockMvc.perform(post("/v1/auth/restablecer-contrasena")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"abc\",\"nuevaContrasena\":\"NuevaClave2026\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void losDemasEndpointsSiguenProtegidosConElCuerpoUniforme() throws Exception {
        mockMvc.perform(get("/v1/usuarios/perfil"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"))
                .andExpect(jsonPath("$.message").value("Debes iniciar sesión para acceder a este recurso"))
                .andExpect(jsonPath("$.timestamp").exists())
                // Ni el formato anterior {datetime, message, details} ni detalles internos
                .andExpect(jsonPath("$.details").doesNotExist())
                .andExpect(jsonPath("$.datetime").doesNotExist())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void unTokenVencidoDevuelve401SesionExpirada() throws Exception {
        when(jwtTokenUtil.getUsernameFromToken("vencido")).thenThrow(new JwtException("Token expirado"));

        mockMvc.perform(get("/v1/usuarios/perfil").header(HttpHeaders.AUTHORIZATION, "Bearer vencido"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.codigo").value("SESION_EXPIRADA"))
                .andExpect(jsonPath("$.message").value("Tu sesión expiró. Inicia sesión nuevamente."));
    }

    @Test
    void elTokenDeUnUsuarioDesactivadoDevuelve401ComoUnTokenInvalido() throws Exception {
        tokenValidoDe(false);

        mockMvc.perform(get("/v1/usuarios/perfil").header(HttpHeaders.AUTHORIZATION, "Bearer firmado"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"))
                // El mismo mensaje que sin token: no revela que la cuenta existe y está desactivada
                .andExpect(jsonPath("$.message").value("Debes iniciar sesión para acceder a este recurso"))
                .andExpect(content().string(not(containsString("activ"))));
    }

    @Test
    void elMismoTokenDeUnUsuarioActivoPasaLaSeguridad() throws Exception {
        tokenValidoDe(true);

        // La ruta no existe en este slice de prueba: un 404 (y no 401) demuestra que se autenticó
        mockMvc.perform(get("/v1/usuarios/perfil").header(HttpHeaders.AUTHORIZATION, "Bearer firmado"))
                .andExpect(status().isNotFound());
    }

    private void tokenValidoDe(boolean activo) {
        Usuarios usuario = new Usuarios();
        usuario.setId(7);
        usuario.setCorreo("ana@uees.edu.ec");
        usuario.setActivo(activo);
        when(jwtTokenUtil.getUsernameFromToken("firmado")).thenReturn("ana@uees.edu.ec");
        when(jwtUserDetailsService.loadUserByUsername("ana@uees.edu.ec")).thenReturn(
                new CustomUserDetails(usuario, List.of(new SimpleGrantedAuthority("ROLE_EMPRENDEDOR"))));
        when(jwtTokenUtil.validateToken(eq("firmado"), any())).thenReturn(true);
    }

    @Test
    void unTokenInvalidoDevuelve401NoAutenticado() throws Exception {
        when(jwtTokenUtil.getUsernameFromToken("alterado")).thenThrow(new JwtException("Token inválido"));

        mockMvc.perform(get("/v1/usuarios/perfil").header(HttpHeaders.AUTHORIZATION, "Bearer alterado"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }
}
