package com.example.eureka.auth.aplication.services;

import com.example.eureka.auth.domain.Roles;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.auth.infrastructure.dto.response.SesionRenovadaDTO;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.util.CustomUserDetails;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Renovación de sesión (RF-39) con JwtTokenUtil real: conserva el inicio de sesión, respeta la duración
 * máxima (valores límite en torno a las 12 horas) y no "lava" sesiones cerradas.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RenovacionSesionServiceImplTest {

    private static final String SECRETO = "a94e2add967822b3890e1451a7689989727c91390d9f94a08e1a1301b90487da";
    private static final Duration MAXIMA = Duration.ofHours(12);

    @Mock
    private InvalidacionSesiones invalidacionSesiones;

    private final Instant ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    private JwtTokenUtil jwt;
    private RenovacionSesionServiceImpl servicio;
    private CustomUserDetails ana;

    @BeforeEach
    void setUp() {
        jwt = new JwtTokenUtil();
        ReflectionTestUtils.setField(jwt, "secret", SECRETO);
        servicio = new RenovacionSesionServiceImpl(jwt, invalidacionSesiones, Clock.fixed(ahora, ZoneOffset.UTC), MAXIMA);
        ana = usuario(true);
        when(invalidacionSesiones.tokenInvalidado(eq(7), any())).thenReturn(false);
    }

    @Test
    void renovarEmiteUnTokenDe5HorasQueConservaElInicioDeSesion() {
        Instant inicio = ahora.minus(Duration.ofHours(1));
        String actual = token(inicio, inicio, ahora.plus(Duration.ofHours(4)));

        SesionRenovadaDTO renovada = servicio.renovar(ana, actual);

        assertThat(renovada.jwtToken()).isNotEqualTo(actual);
        assertThat(renovada.expiraEn()).isEqualTo(ahora.plus(Duration.ofHours(5)));
        assertThat(renovada.inicioSesion()).isEqualTo(inicio);
        assertThat(renovada.renovableHasta()).isEqualTo(inicio.plus(MAXIMA));
        assertThat(jwt.getUsernameFromToken(renovada.jwtToken())).isEqualTo("ana@uees.edu.ec");
        assertThat(jwt.getInicioSesion(renovada.jwtToken())).isEqualTo(inicio);
        assertThat(jwt.getExpirationDateFromToken(renovada.jwtToken()).toInstant()).isEqualTo(renovada.expiraEn());
        assertThat(jwt.validateToken(renovada.jwtToken(), ana)).isTrue();
    }

    @Test
    void cercaDelMaximoElTokenRenovadoNoPasaDelLimite() {
        Instant inicio = ahora.minus(Duration.ofHours(10));
        SesionRenovadaDTO renovada = servicio.renovar(ana, token(inicio, ahora.minus(Duration.ofHours(1)), ahora.plusSeconds(60)));

        assertThat(renovada.expiraEn()).isEqualTo(inicio.plus(MAXIMA)).isEqualTo(ahora.plus(Duration.ofHours(2)));
    }

    /** Valores límite: a 1 s del máximo se renueva (por 1 s); en el máximo exacto ya no */
    @Test
    void alLlegarALaDuracionMaximaSeRechazaCon403() {
        Instant inicioJusto = ahora.minus(MAXIMA).plusSeconds(1);
        assertThat(servicio.renovar(ana, token(inicioJusto, ahora.minusSeconds(60), ahora.plusSeconds(60))).expiraEn())
                .isEqualTo(ahora.plusSeconds(1));

        Instant inicioVencido = ahora.minus(MAXIMA);
        assertThatThrownBy(() -> servicio.renovar(ana, token(inicioVencido, ahora.minusSeconds(60), ahora.plusSeconds(60))))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(403);
                    assertThat(e.getCodigo()).isEqualTo("SESION_NO_RENOVABLE");
                });
    }

    @Test
    void unTokenAnteriorAUnRestablecimientoDeContrasenaNoSeRenueva() {
        when(invalidacionSesiones.tokenInvalidado(eq(7), any())).thenReturn(true);

        assertThatThrownBy(() -> servicio.renovar(ana, token(ahora.minusSeconds(600), ahora.minusSeconds(600), ahora.plusSeconds(600))))
                .isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void unUsuarioInactivoNoRenueva() {
        CustomUserDetails inactivo = usuario(false);

        assertThatThrownBy(() -> servicio.renovar(inactivo, token(ahora, ahora, ahora.plusSeconds(600))))
                .isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void unTokenSinInicioDeSesionTomaSuFechaDeEmision() {
        Instant emision = ahora.minus(Duration.ofHours(2));
        String heredado = Jwts.builder()
                .subject("ana@uees.edu.ec")
                .issuedAt(Date.from(emision))
                .expiration(Date.from(ahora.plus(Duration.ofHours(3))))
                .signWith(Keys.hmacShaKeyFor(SECRETO.getBytes()))
                .compact();

        assertThat(servicio.renovar(ana, heredado).inicioSesion()).isEqualTo(emision);
    }

    private String token(Instant inicio, Instant emision, Instant expira) {
        return jwt.generarTokenRenovado(ana, inicio, emision, expira);
    }

    private static CustomUserDetails usuario(boolean activo) {
        Usuarios usuario = new Usuarios();
        usuario.setId(7);
        usuario.setCorreo("ana@uees.edu.ec");
        usuario.setActivo(activo);
        usuario.setRol(new Roles(2, "EMPRENDEDOR"));
        return new CustomUserDetails(usuario, List.of(new SimpleGrantedAuthority("ROLE_EMPRENDEDOR")));
    }
}
