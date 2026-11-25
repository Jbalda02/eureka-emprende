package com.example.eureka.auth.infrastructure.controller;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.auth.infrastructure.dto.converter.UsuarioConverter;
import com.example.eureka.auth.port.in.UsuariosService;
import com.example.eureka.shared.config.WebSecurityConfig;
import com.example.eureka.shared.config.security.JwtAuthenticationEntryPoint;
import com.example.eureka.shared.config.security.JwtRequestFilter;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * POST /v1/usuarios crea un usuario con el rol que venga en el cuerpo (incluido ADMINISTRADOR).
 * Antes bastaba cualquier sesión: un EMPRENDEDOR podía crear administradores. Ahora exige el rol
 * ADMINISTRADOR (cadena de seguridad y @PreAuthorize reales).
 */
@WebMvcTest(controllers = UsuariosController.class)
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class})
class UsuariosCreacionSeguridadTest {

    private static final String ADMIN_NUEVO = "{\"nombre\":\"Eva\",\"apellido\":\"Ruiz\",\"genero\":\"Femenino\","
            + "\"correo\":\"eva@uees.edu.ec\",\"contrasena\":\"Clave2026\",\"rol\":{\"id\":1}}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UsuariosService usuariosService;

    @MockitoBean
    private UsuarioConverter usuarioConverter;

    @MockitoBean
    private JwtUserDetailsService jwtUserDetailsService;

    @MockitoBean
    private JwtTokenUtil jwtTokenUtil;

    @MockitoBean
    private InvalidacionSesiones invalidacionSesiones;

    @MockitoBean
    private LimiteSolicitudesRecuperacion limiteSolicitudesRecuperacion;

    @Test
    @WithMockUser(roles = "ADMINISTRADOR")
    void unAdministradorPuedeCrearUsuarios() throws Exception {
        when(usuariosService.crearUsuario(any())).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(post("/v1/usuarios").contentType(MediaType.APPLICATION_JSON).content(ADMIN_NUEVO))
                .andExpect(status().isOk());

        verify(usuariosService).crearUsuario(any(Usuarios.class));
    }

    @Test
    @WithMockUser(roles = "EMPRENDEDOR")
    void unEmprendedorNoPuedeCrearUsuarios() throws Exception {
        mockMvc.perform(post("/v1/usuarios").contentType(MediaType.APPLICATION_JSON).content(ADMIN_NUEVO))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));

        verify(usuariosService, never()).crearUsuario(any());
    }

    // ------------------------------------------------------------------ activar / inactivar / editar
    // Antes se comparaba getRol().getNombre() con "ROLE_ADMINISTRADOR" y la base guarda "ADMINISTRADOR":
    // un administrador recibía 403. Ahora se usa la autoridad del principal

    @Test
    @WithMockUser(roles = "ADMINISTRADOR")
    void unAdministradorPuedeInactivarYActivarUsuarios() throws Exception {
        mockMvc.perform(put("/v1/usuarios/5/inactivate")).andExpect(status().isOk());
        mockMvc.perform(put("/v1/usuarios/5/activate")).andExpect(status().isOk());

        verify(usuariosService).inactivarUsuario(5);
        verify(usuariosService).activarUsuario(5);
    }

    @Test
    @WithMockUser(roles = "EMPRENDEDOR")
    void unEmprendedorRecibe403AlInactivarOActivar() throws Exception {
        mockMvc.perform(put("/v1/usuarios/5/inactivate"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"))
                .andExpect(jsonPath("$.message").value("Solo los administradores pueden inactivar usuarios"));
        mockMvc.perform(put("/v1/usuarios/5/activate"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Solo los administradores pueden activar usuarios"));

        verify(usuariosService, never()).inactivarUsuario(any());
        verify(usuariosService, never()).activarUsuario(any());
    }

    @Test
    @WithMockUser(roles = "ADMINISTRADOR")
    void unAdministradorPuedeEditarAOtroUsuario() throws Exception {
        sesionDe(1);
        when(usuariosService.obtenerUsuarioPorId(5)).thenReturn(Optional.of(usuarioConId(5)));
        when(usuariosService.actualizarUsuario(any())).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/v1/usuarios/5").contentType(MediaType.APPLICATION_JSON).content(PERFIL))
                .andExpect(status().isOk());

        verify(usuariosService).actualizarUsuario(any());
    }

    @Test
    @WithMockUser(roles = "EMPRENDEDOR")
    void unEmprendedorNoPuedeEditarAOtroUsuarioPeroSiASiMismo() throws Exception {
        sesionDe(1);
        when(usuariosService.obtenerUsuarioPorId(1)).thenReturn(Optional.of(usuarioConId(1)));
        when(usuariosService.actualizarUsuario(any())).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/v1/usuarios/5").contentType(MediaType.APPLICATION_JSON).content(PERFIL))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        mockMvc.perform(put("/v1/usuarios/1").contentType(MediaType.APPLICATION_JSON).content(PERFIL))
                .andExpect(status().isOk());
    }

    // ------------------------------------------------------------------ validación del PUT heredado (T3.6)

    @Test
    @WithMockUser(roles = "EMPRENDEDOR")
    void elPutHeredadoSinGeneroNiFechaDevuelve400SinGuardar() throws Exception {
        sesionDe(1);
        mockMvc.perform(put("/v1/usuarios/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ana\",\"apellido\":\"Pérez\",\"correo\":\"no-es-correo\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("El género es obligatorio")))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("La fecha de nacimiento es obligatoria")))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("El correo no tiene un formato válido")));
        verify(usuariosService, never()).actualizarUsuario(any());
    }

    @Test
    @WithMockUser(roles = "EMPRENDEDOR")
    void elPutHeredadoConElCorreoDeOtraCuentaDevuelve400() throws Exception {
        sesionDe(1);
        when(usuariosService.obtenerUsuarioPorId(1)).thenReturn(Optional.of(usuarioConId(1)));
        when(usuariosService.findByEmail("ana@uees.edu.ec")).thenReturn(usuarioConId(9));

        mockMvc.perform(put("/v1/usuarios/1").contentType(MediaType.APPLICATION_JSON).content(PERFIL))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_INVALIDA"))
                .andExpect(jsonPath("$.message").value("El correo ana@uees.edu.ec ya está en uso"));
        verify(usuariosService, never()).actualizarUsuario(any());
    }

    @Test
    @WithMockUser(roles = "EMPRENDEDOR")
    void elPutHeredadoIgnoraLosCamposDelAntiguoDto() throws Exception {
        sesionDe(1);
        when(usuariosService.obtenerUsuarioPorId(1)).thenReturn(Optional.of(usuarioConId(1)));
        when(usuariosService.actualizarUsuario(any())).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/v1/usuarios/1").contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL.replace("{", "{\"id\":1,\"activo\":false,\"nombreRol\":\"ADMINISTRADOR\",")))
                .andExpect(status().isOk());
    }

    /** Cuerpo válido: desde el Sprint 3 el PUT valida los datos (RF-03) */
    private static final String PERFIL = "{\"nombre\":\"Ana\",\"apellido\":\"Pérez\",\"genero\":\"Femenino\","
            + "\"correo\":\"ana@uees.edu.ec\",\"fechaNacimiento\":\"2001-05-10T05:00:00.000Z\"}";

    /** @WithMockUser autentica como "user" */
    private void sesionDe(int id) {
        when(usuariosService.findByEmail("user")).thenReturn(usuarioConId(id));
    }

    private static Usuarios usuarioConId(int id) {
        Usuarios usuario = new Usuarios();
        usuario.setId(id);
        usuario.setActivo(true);
        return usuario;
    }

    @Test
    void sinSesionNoSePuedeCrearUsuarios() throws Exception {
        mockMvc.perform(post("/v1/usuarios").contentType(MediaType.APPLICATION_JSON).content(ADMIN_NUEVO))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));

        verify(usuariosService, never()).crearUsuario(any());
    }
}
