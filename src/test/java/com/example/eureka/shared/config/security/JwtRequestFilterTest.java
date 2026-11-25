package com.example.eureka.shared.config.security;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.auth.port.out.ITokenRestablecimientoRepository;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.util.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Un token válido de un usuario desactivado no autentica la petición: el usuario pierde el acceso
 * sin esperar a que el token venza. La petición sigue por la cadena y la seguridad responde 401.
 */
class JwtRequestFilterTest {

    private static final String CORREO = "ana@uees.edu.ec";
    private static final String TOKEN = "token-firmado";

    private JwtUserDetailsService userDetailsService;
    private JwtTokenUtil jwtTokenUtil;
    private InvalidacionSesiones invalidacionSesiones;
    private JwtRequestFilter filtro;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        userDetailsService = mock(JwtUserDetailsService.class);
        jwtTokenUtil = mock(JwtTokenUtil.class);
        invalidacionSesiones = mock(InvalidacionSesiones.class);
        filtro = new JwtRequestFilter(userDetailsService, jwtTokenUtil, invalidacionSesiones);
        when(jwtTokenUtil.getUsernameFromToken(TOKEN)).thenReturn(CORREO);
        when(jwtTokenUtil.validateToken(any(), any())).thenReturn(true);
        when(jwtTokenUtil.getIssuedAtDateFromToken(TOKEN)).thenReturn(Date.from(EMITIDO));
    }

    private static final Instant EMITIDO = Instant.parse("2026-11-24T15:00:00Z");

    @Test
    void unTokenEmitidoAntesDeRestablecerLaContrasenaNoAutentica() throws Exception {
        when(userDetailsService.loadUserByUsername(CORREO)).thenReturn(detalles(true));
        when(invalidacionSesiones.tokenInvalidado(7, EMITIDO)).thenReturn(true);

        MockFilterChain cadena = filtrar();

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(cadena.getRequest()).isNotNull();
    }

    @Test
    void unTokenNoInvalidadoAutentica() throws Exception {
        when(userDetailsService.loadUserByUsername(CORREO)).thenReturn(detalles(true));
        when(invalidacionSesiones.tokenInvalidado(7, EMITIDO)).thenReturn(false);

        filtrar();

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
    }

    /**
     * Flujo completo con el JwtTokenUtil y la InvalidacionSesiones reales (solo el repositorio simulado):
     * el token de antes del restablecimiento deja de valer y el del login posterior funciona
     */
    @Test
    void restablecerLaContrasenaCierraLaSesionAnteriorYPermiteLaNueva() throws Exception {
        JwtTokenUtil util = new JwtTokenUtil();
        ReflectionTestUtils.setField(util, "secret", "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef");
        ITokenRestablecimientoRepository repositorio = mock(ITokenRestablecimientoRepository.class);
        InvalidacionSesiones real = new InvalidacionSesiones(repositorio, Clock.systemUTC(), Duration.ofSeconds(30));
        JwtRequestFilter filtroReal = new JwtRequestFilter(userDetailsService, util, real);
        CustomUserDetails ana = detalles(true);
        when(userDetailsService.loadUserByUsername(CORREO)).thenReturn(ana);

        String tokenAnterior = util.generateToken(ana);
        assertThat(autenticaCon(filtroReal, tokenAnterior)).isTrue();

        // Restablece la contraseña 2 s después de emitido el token (iat tiene precisión de segundos)
        Instant emision = util.getIssuedAtDateFromToken(tokenAnterior).toInstant();
        when(repositorio.ultimoRestablecimiento(7)).thenReturn(emision.plusSeconds(2).plusMillis(300));
        real.alRestablecerContrasena(7);
        assertThat(autenticaCon(filtroReal, tokenAnterior)).isFalse();

        // Un login posterior al restablecimiento (simulado con un restablecimiento en el pasado)
        when(repositorio.ultimoRestablecimiento(7)).thenReturn(emision.minusSeconds(60));
        real.alRestablecerContrasena(7);
        String tokenNuevo = util.generateToken(ana);
        assertThat(autenticaCon(filtroReal, tokenNuevo)).isTrue();
    }

    private static boolean autenticaCon(JwtRequestFilter filtro, String token) throws Exception {
        SecurityContextHolder.clearContext();
        MockHttpServletRequest peticion = new MockHttpServletRequest("GET", "/v1/usuarios/perfil");
        peticion.addHeader("Authorization", "Bearer " + token);
        filtro.doFilter(peticion, new MockHttpServletResponse(), new MockFilterChain());
        boolean autenticado = SecurityContextHolder.getContext().getAuthentication() != null;
        SecurityContextHolder.clearContext();
        return autenticado;
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void unUsuarioActivoConTokenValidoQuedaAutenticado() throws Exception {
        when(userDetailsService.loadUserByUsername(CORREO)).thenReturn(detalles(true));

        MockFilterChain cadena = filtrar();

        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        assertThat(autenticacion).isNotNull();
        assertThat(autenticacion.getName()).isEqualTo(CORREO);
        assertThat(cadena.getRequest()).isNotNull();
    }

    @Test
    void unUsuarioDesactivadoConTokenValidoNoQuedaAutenticado() throws Exception {
        when(userDetailsService.loadUserByUsername(CORREO)).thenReturn(detalles(false));

        MockFilterChain cadena = filtrar();

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        // La petición continúa: es la cadena de seguridad la que responde 401 con el entry point
        assertThat(cadena.getRequest()).isNotNull();
        // Ni siquiera se valida el token: la cuenta desactivada basta para rechazarlo
        verify(jwtTokenUtil, never()).validateToken(any(), any());
    }

    @Test
    void elTokenDeUnUsuarioBorradoNoAutenticaYNoLanzaExcepcion() throws Exception {
        when(userDetailsService.loadUserByUsername(CORREO)).thenThrow(new UsernameNotFoundException("User not found"));

        MockFilterChain cadena = filtrar();

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        // La petición continúa y la cadena de seguridad responde 401 con el entry point
        assertThat(cadena.getRequest()).isNotNull();
        verify(jwtTokenUtil, never()).validateToken(any(), any());
    }

    private MockFilterChain filtrar() throws Exception {
        MockHttpServletRequest peticion = new MockHttpServletRequest("GET", "/v1/usuarios/perfil");
        peticion.addHeader("Authorization", "Bearer " + TOKEN);
        MockFilterChain cadena = new MockFilterChain();
        filtro.doFilter(peticion, new MockHttpServletResponse(), cadena);
        return cadena;
    }

    private static CustomUserDetails detalles(boolean activo) {
        Usuarios usuario = new Usuarios();
        usuario.setId(7);
        usuario.setCorreo(CORREO);
        usuario.setActivo(activo);
        return new CustomUserDetails(usuario, List.of(new SimpleGrantedAuthority("ROLE_EMPRENDEDOR")));
    }
}
