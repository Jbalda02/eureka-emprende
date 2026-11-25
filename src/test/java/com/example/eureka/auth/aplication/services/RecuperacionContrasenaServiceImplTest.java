package com.example.eureka.auth.aplication.services;

import com.example.eureka.auth.domain.PoliticaContrasena;
import com.example.eureka.auth.domain.TokenRestablecimientoContrasena;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.auth.exception.RecuperacionContrasenaException;
import com.example.eureka.auth.exception.RecuperacionContrasenaException.Motivo;
import com.example.eureka.auth.port.out.ITokenRestablecimientoRepository;
import com.example.eureka.auth.port.out.IUserRepository;
import com.example.eureka.shared.mail.CorreoException;
import com.example.eureka.shared.mail.port.CorreoPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Recuperación de contraseña (RF-36, RNF-08, RNF-13). La vigencia usa los valores límite del
 * Entregable 04, Caso 3 (variante robusta): -1, 0, 1, 15, 29, 30 y 31 minutos desde la emisión.
 */
class RecuperacionContrasenaServiceImplTest {

    private static final Instant EMISION = Instant.parse("2026-11-24T15:00:00Z");
    private static final String CORREO = "ana@uees.edu.ec";
    private static final String TOKEN = "token-de-prueba-en-claro";
    private static final Pattern ENLACE =
            Pattern.compile("^http://localhost:4200/restablecer-contrasena\\?token=([A-Za-z0-9_-]{43})$", Pattern.MULTILINE);

    private IUserRepository userRepository;
    private ITokenRestablecimientoRepository tokenRepository;
    private CorreoPort correoPort;
    private PasswordEncoder passwordEncoder;
    private InvalidacionSesiones invalidacionSesiones;
    private Usuarios usuario;

    @BeforeEach
    void setUp() {
        userRepository = mock(IUserRepository.class);
        tokenRepository = mock(ITokenRestablecimientoRepository.class);
        correoPort = mock(CorreoPort.class);
        passwordEncoder = mock(PasswordEncoder.class);
        invalidacionSesiones = mock(InvalidacionSesiones.class);
        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "bcrypt(" + inv.getArgument(0) + ")");
        when(tokenRepository.marcarComoUsado(anyLong(), any())).thenReturn(1);

        usuario = new Usuarios();
        usuario.setId(7);
        usuario.setNombre("Ana");
        usuario.setCorreo(CORREO);
        usuario.setContrasena("hash-anterior");
        usuario.setActivo(true);
    }

    private RecuperacionContrasenaServiceImpl servicioEn(Instant ahora) {
        return servicioEn(ahora, "http://localhost:4200");
    }

    private RecuperacionContrasenaServiceImpl servicioEn(Instant ahora, String frontendBaseUrl) {
        return new RecuperacionContrasenaServiceImpl(userRepository, tokenRepository, correoPort, passwordEncoder,
                Clock.fixed(ahora, ZoneOffset.UTC), TransactionOperations.withoutTransaction(), invalidacionSesiones,
                frontendBaseUrl);
    }

    private TokenRestablecimientoContrasena tokenEmitido() {
        TokenRestablecimientoContrasena token = TokenRestablecimientoContrasena.emitir(
                usuario, RecuperacionContrasenaServiceImpl.hashToken(TOKEN), EMISION);
        token.setId(99L);
        when(tokenRepository.findByTokenHash(RecuperacionContrasenaServiceImpl.hashToken(TOKEN)))
                .thenReturn(Optional.of(token));
        return token;
    }

    @Nested
    class SolicitarRecuperacion {

        @Test
        void usuarioActivoRecibeUnEnlaceNuevoYSoloSeGuardaElHashDelToken() {
            when(userRepository.findByCorreo(CORREO)).thenReturn(usuario);

            servicioEn(EMISION).solicitarRecuperacion(CORREO);

            ArgumentCaptor<String> cuerpo = ArgumentCaptor.forClass(String.class);
            verify(correoPort).enviar(eq(CORREO), anyString(), cuerpo.capture());
            Matcher enlace = ENLACE.matcher(cuerpo.getValue());
            assertThat(enlace.find()).as("el correo contiene el enlace del frontend").isTrue();
            String tokenEnClaro = enlace.group(1);

            ArgumentCaptor<TokenRestablecimientoContrasena> guardado =
                    ArgumentCaptor.forClass(TokenRestablecimientoContrasena.class);
            verify(tokenRepository).save(guardado.capture());
            TokenRestablecimientoContrasena token = guardado.getValue();
            assertThat(token.getUsuario()).isSameAs(usuario);
            assertThat(token.getTokenHash())
                    .isEqualTo(RecuperacionContrasenaServiceImpl.hashToken(tokenEnClaro))
                    .matches("[0-9a-f]{64}")
                    .doesNotContain(tokenEnClaro);
            assertThat(token.getFechaCreacion()).isEqualTo(EMISION);
            assertThat(token.getFechaExpiracion()).isEqualTo(EMISION.plus(Duration.ofMinutes(30)));
            assertThat(token.getFechaUso()).isNull();
        }

        @Test
        void invalidaLosEnlacesPendientesAntesDeEmitirUnoNuevo() {
            when(userRepository.findByCorreo(CORREO)).thenReturn(usuario);

            servicioEn(EMISION).solicitarRecuperacion(CORREO);

            var orden = inOrder(tokenRepository, correoPort);
            orden.verify(tokenRepository).eliminarPendientesDelUsuario(7);
            orden.verify(tokenRepository).save(any());
            orden.verify(correoPort).enviar(anyString(), anyString(), anyString());
        }

        @Test
        void cadaSolicitudGeneraUnTokenDistinto() {
            when(userRepository.findByCorreo(CORREO)).thenReturn(usuario);
            RecuperacionContrasenaServiceImpl servicio = servicioEn(EMISION);

            servicio.solicitarRecuperacion(CORREO);
            servicio.solicitarRecuperacion(CORREO);

            ArgumentCaptor<TokenRestablecimientoContrasena> guardados =
                    ArgumentCaptor.forClass(TokenRestablecimientoContrasena.class);
            verify(tokenRepository, times(2)).save(guardados.capture());
            assertThat(guardados.getAllValues().get(0).getTokenHash())
                    .isNotEqualTo(guardados.getAllValues().get(1).getTokenHash());
        }

        @Test
        void correoInexistenteNoEmiteTokenNiEnviaCorreo() {
            when(userRepository.findByCorreo("nadie@uees.edu.ec")).thenReturn(null);

            assertThatCode(() -> servicioEn(EMISION).solicitarRecuperacion("nadie@uees.edu.ec"))
                    .doesNotThrowAnyException();

            verify(tokenRepository, never()).eliminarPendientesDelUsuario(anyInt());
            verify(tokenRepository, never()).save(any());
            verify(correoPort, never()).enviar(anyString(), anyString(), anyString());
        }

        @Test
        void usuarioInactivoNoRecibeEnlace() {
            usuario.setActivo(false);
            when(userRepository.findByCorreo(CORREO)).thenReturn(usuario);

            servicioEn(EMISION).solicitarRecuperacion(CORREO);

            verify(tokenRepository, never()).save(any());
            verify(correoPort, never()).enviar(anyString(), anyString(), anyString());
        }

        @Test
        void unFalloDelServidorDeCorreoNoSePropagaAlUsuario() {
            when(userRepository.findByCorreo(CORREO)).thenReturn(usuario);
            doThrow(new CorreoException("SMTP caído", new RuntimeException("Connection refused")))
                    .when(correoPort).enviar(anyString(), anyString(), anyString());

            assertThatCode(() -> servicioEn(EMISION).solicitarRecuperacion(CORREO)).doesNotThrowAnyException();

            verify(tokenRepository).save(any());
        }

        @Test
        void unFalloDeLaBaseDeDatosNoSePropagaNiEnviaCorreo() {
            when(userRepository.findByCorreo(CORREO)).thenThrow(new IllegalStateException("conexión rechazada"));

            assertThatCode(() -> servicioEn(EMISION).solicitarRecuperacion(CORREO)).doesNotThrowAnyException();

            verify(correoPort, never()).enviar(anyString(), anyString(), anyString());
        }

        @Test
        void ignoraEspaciosAlrededorDelCorreoYLaBarraFinalDeLaUrlDelFrontend() {
            when(userRepository.findByCorreo(CORREO)).thenReturn(usuario);

            servicioEn(EMISION, "http://localhost:4200/").solicitarRecuperacion("  " + CORREO + " ");

            ArgumentCaptor<String> cuerpo = ArgumentCaptor.forClass(String.class);
            verify(correoPort).enviar(eq(CORREO), anyString(), cuerpo.capture());
            assertThat(ENLACE.matcher(cuerpo.getValue()).find()).isTrue();
        }
    }

    @Nested
    class RestablecerContrasena {

        @ParameterizedTest(name = "a los {0} minutos el enlace es válido")
        @ValueSource(ints = {0, 1, 15, 29, 30})
        void elEnlaceEsValidoDesdeSuEmisionHastaLos30MinutosInclusive(int minutos) {
            tokenEmitido();
            Instant ahora = EMISION.plus(Duration.ofMinutes(minutos));

            servicioEn(ahora).restablecerContrasena(TOKEN, "NuevaClave2026");

            verify(tokenRepository).marcarComoUsado(99L, ahora);
            verify(passwordEncoder).encode("NuevaClave2026");
            verify(userRepository).save(usuario);
            assertThat(usuario.getContrasena()).isEqualTo("bcrypt(NuevaClave2026)");
            // Cierra las sesiones abiertas del usuario
            verify(invalidacionSesiones).alRestablecerContrasena(7);
        }

        @Test
        void aLos31MinutosElEnlaceEstaVencido() {
            tokenEmitido();

            assertRechazo(EMISION.plus(Duration.ofMinutes(31)), TOKEN, "NuevaClave2026", Motivo.TOKEN_VENCIDO);
        }

        @Test
        void unSegundoDespuesDeLos30MinutosElEnlaceYaEstaVencido() {
            tokenEmitido();

            assertRechazo(EMISION.plus(Duration.ofMinutes(30)).plusSeconds(1), TOKEN, "NuevaClave2026",
                    Motivo.TOKEN_VENCIDO);
        }

        @Test
        void unaFechaDeEmisionFuturaEsInvalida() {
            tokenEmitido();

            assertRechazo(EMISION.minus(Duration.ofMinutes(1)), TOKEN, "NuevaClave2026", Motivo.TOKEN_INVALIDO);
        }

        @Test
        void unEnlaceYaUsadoNoPuedeVolverAUsarse() {
            tokenEmitido().setFechaUso(EMISION.plus(Duration.ofMinutes(5)));

            assertRechazo(EMISION.plus(Duration.ofMinutes(10)), TOKEN, "NuevaClave2026", Motivo.TOKEN_USADO);
        }

        @Test
        void siOtraPeticionConsumioElTokenPrimeroNoCambiaLaContrasena() {
            tokenEmitido();
            when(tokenRepository.marcarComoUsado(anyLong(), any())).thenReturn(0);

            assertThatThrownBy(() -> servicioEn(EMISION.plus(Duration.ofMinutes(2)))
                    .restablecerContrasena(TOKEN, "NuevaClave2026"))
                    .isInstanceOf(RecuperacionContrasenaException.class)
                    .extracting("motivo").isEqualTo(Motivo.TOKEN_USADO);
            verify(userRepository, never()).save(any());
            assertThat(usuario.getContrasena()).isEqualTo("hash-anterior");
        }

        @Test
        void unTokenInexistenteEsInvalido() {
            when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

            assertRechazo(EMISION, "token-que-no-existe", "NuevaClave2026", Motivo.TOKEN_INVALIDO);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = "   ")
        void unTokenVacioEsInvalido(String token) {
            assertRechazo(EMISION, token, "NuevaClave2026", Motivo.TOKEN_INVALIDO);
            verify(tokenRepository, never()).findByTokenHash(any());
        }

        @Test
        void elEnlaceDeUnUsuarioInactivoNoSirve() {
            tokenEmitido();
            usuario.setActivo(false);

            assertRechazo(EMISION.plus(Duration.ofMinutes(1)), TOKEN, "NuevaClave2026", Motivo.TOKEN_INVALIDO);
        }

        @ParameterizedTest(name = "rechaza la contraseña débil \"{0}\"")
        @NullAndEmptySource
        @ValueSource(strings = {"abc1234", "solamenteletras", "12345678", "        "})
        void rechazaUnaContrasenaDebilSinConsumirElToken(String contrasena) {
            tokenEmitido();

            assertThatThrownBy(() -> servicioEn(EMISION.plus(Duration.ofMinutes(1)))
                    .restablecerContrasena(TOKEN, contrasena))
                    .isInstanceOf(RecuperacionContrasenaException.class)
                    .hasMessage(PoliticaContrasena.MENSAJE_DEBIL)
                    .extracting("motivo").isEqualTo(Motivo.CONTRASENA_DEBIL);
            verify(tokenRepository, never()).marcarComoUsado(anyLong(), any());
            verify(userRepository, never()).save(any());
        }

        @Test
        void aceptaLaContrasenaDeLongitudMinima() {
            tokenEmitido();

            servicioEn(EMISION.plus(Duration.ofMinutes(1))).restablecerContrasena(TOKEN, "abcdefg1");

            verify(userRepository).save(usuario);
        }

        private void assertRechazo(Instant ahora, String token, String contrasena, Motivo esperado) {
            assertThatThrownBy(() -> servicioEn(ahora).restablecerContrasena(token, contrasena))
                    .isInstanceOf(RecuperacionContrasenaException.class)
                    .extracting("motivo").isEqualTo(esperado);
            verify(tokenRepository, never()).marcarComoUsado(anyLong(), any());
            verify(passwordEncoder, never()).encode(anyString());
            verify(userRepository, never()).save(any());
            assertThat(usuario.getContrasena()).isEqualTo("hash-anterior");
            // Un intento fallido no cierra las sesiones del usuario
            verify(invalidacionSesiones, never()).alRestablecerContrasena(any());
        }
    }
}
