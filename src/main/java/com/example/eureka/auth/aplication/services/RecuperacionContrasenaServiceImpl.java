package com.example.eureka.auth.aplication.services;

import com.example.eureka.auth.domain.PoliticaContrasena;
import com.example.eureka.auth.domain.TokenRestablecimientoContrasena;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.auth.exception.RecuperacionContrasenaException;
import com.example.eureka.auth.exception.RecuperacionContrasenaException.Motivo;
import com.example.eureka.auth.port.in.RecuperacionContrasenaService;
import com.example.eureka.auth.port.out.ITokenRestablecimientoRepository;
import com.example.eureka.auth.port.out.IUserRepository;
import com.example.eureka.shared.logging.RegistroOperacion;
import com.example.eureka.shared.mail.port.CorreoPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Recuperación de contraseña (RF-36) con enlaces de vigencia limitada y uso único (RNF-08),
 * envío por el correo configurado (RNF-20) y log estructurado de cada resultado (RNF-15).
 */
@Slf4j
@Service
public class RecuperacionContrasenaServiceImpl implements RecuperacionContrasenaService {

    static final String MODULO = "auth";
    static final String OPERACION_SOLICITAR = "solicitar_recuperacion_contrasena";
    static final String OPERACION_RESTABLECER = "restablecer_contrasena";

    static final String RUTA_FRONTEND = "/restablecer-contrasena";
    static final String ASUNTO = "Restablece tu contraseña de Conecta Emprende";

    static final String MENSAJE_TOKEN_INVALIDO =
            "El enlace para restablecer la contraseña no es válido. Solicita uno nuevo.";
    static final String MENSAJE_TOKEN_VENCIDO =
            "El enlace para restablecer la contraseña venció. Solicita uno nuevo.";
    static final String MENSAJE_TOKEN_USADO =
            "El enlace para restablecer la contraseña ya fue utilizado. Si lo necesitas, solicita uno nuevo.";

    /** 32 bytes aleatorios = 256 bits de entropía */
    private static final int BYTES_TOKEN = 32;

    private final IUserRepository userRepository;
    private final ITokenRestablecimientoRepository tokenRepository;
    private final CorreoPort correoPort;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final TransactionOperations transacciones;
    private final InvalidacionSesiones invalidacionSesiones;
    private final String frontendBaseUrl;
    private final SecureRandom random = new SecureRandom();

    public RecuperacionContrasenaServiceImpl(IUserRepository userRepository,
                                             ITokenRestablecimientoRepository tokenRepository,
                                             CorreoPort correoPort,
                                             PasswordEncoder passwordEncoder,
                                             Clock clock,
                                             TransactionOperations transacciones,
                                             InvalidacionSesiones invalidacionSesiones,
                                             @Value("${app.frontend-base-url:http://localhost:4200}") String frontendBaseUrl) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.correoPort = correoPort;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.transacciones = transacciones;
        this.invalidacionSesiones = invalidacionSesiones;
        this.frontendBaseUrl = quitarBarraFinal(frontendBaseUrl);
    }

    /**
     * Se ejecuta en segundo plano: la respuesta HTTP no espera al servidor de correo y tarda lo mismo
     * exista o no la cuenta, para no revelar qué correos están registrados.
     */
    @Async
    @Override
    public void solicitarRecuperacion(String correo) {
        String correoBuscado = correo == null ? "" : correo.trim();

        // La transacción cubre solo la base de datos; el envío SMTP no retiene una conexión del pool
        Emision emision;
        try {
            emision = transacciones.execute(estado -> emitirToken(correoBuscado));
        } catch (RuntimeException e) {
            RegistroOperacion.error(log, MODULO, OPERACION_SOLICITAR, "error_interno", null, e);
            return;
        }
        if (emision == null) {
            return;
        }

        Usuarios usuario = emision.usuario();
        try {
            correoPort.enviar(usuario.getCorreo(), ASUNTO, cuerpoCorreo(usuario, emision.enlace()));
            RegistroOperacion.info(log, MODULO, OPERACION_SOLICITAR, "correo_enviado", usuario.getId());
        } catch (RuntimeException e) {
            // El usuario recibe la misma respuesta genérica; el error queda registrado para diagnóstico
            RegistroOperacion.error(log, MODULO, OPERACION_SOLICITAR, "error_envio_correo", usuario.getId(), e);
        }
    }

    private Emision emitirToken(String correo) {
        Usuarios usuario = userRepository.findByCorreo(correo);
        if (usuario == null) {
            RegistroOperacion.info(log, MODULO, OPERACION_SOLICITAR, "correo_no_registrado", null);
            return null;
        }
        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            RegistroOperacion.warn(log, MODULO, OPERACION_SOLICITAR, "usuario_inactivo", usuario.getId());
            return null;
        }

        // PostgreSQL guarda microsegundos: se trunca para que la fecha leída sea la misma que la emitida
        Instant ahora = clock.instant().truncatedTo(ChronoUnit.MICROS);
        tokenRepository.eliminarPendientesDelUsuario(usuario.getId());

        String token = generarToken();
        tokenRepository.save(TokenRestablecimientoContrasena.emitir(usuario, hashToken(token), ahora));
        RegistroOperacion.info(log, MODULO, OPERACION_SOLICITAR, "token_emitido", usuario.getId());

        return new Emision(usuario, frontendBaseUrl + RUTA_FRONTEND + "?token=" + token);
    }

    @Transactional
    @Override
    public void restablecerContrasena(String token, String nuevaContrasena) {
        Instant ahora = clock.instant();

        TokenRestablecimientoContrasena registro = (token == null || token.isBlank())
                ? null
                : tokenRepository.findByTokenHash(hashToken(token)).orElse(null);
        if (registro == null) {
            throw rechazo("token_inexistente", null, Motivo.TOKEN_INVALIDO, MENSAJE_TOKEN_INVALIDO);
        }

        Usuarios usuario = registro.getUsuario();
        Integer userId = usuario.getId();

        switch (registro.evaluar(ahora)) {
            case USADO -> throw rechazo("token_usado", userId, Motivo.TOKEN_USADO, MENSAJE_TOKEN_USADO);
            case VENCIDO -> throw rechazo("token_vencido", userId, Motivo.TOKEN_VENCIDO, MENSAJE_TOKEN_VENCIDO);
            case EMISION_FUTURA ->
                    throw rechazo("token_emision_futura", userId, Motivo.TOKEN_INVALIDO, MENSAJE_TOKEN_INVALIDO);
            case VIGENTE -> {
                // continúa
            }
        }

        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw rechazo("usuario_inactivo", userId, Motivo.TOKEN_INVALIDO, MENSAJE_TOKEN_INVALIDO);
        }

        String incumplimiento = PoliticaContrasena.incumplimiento(nuevaContrasena).orElse(null);
        if (incumplimiento != null) {
            throw rechazo("contrasena_debil", userId, Motivo.CONTRASENA_DEBIL, incumplimiento);
        }

        // Actualización condicional: si otra petición consumió el token primero, no se cambia nada
        if (tokenRepository.marcarComoUsado(registro.getId(), ahora) == 0) {
            throw rechazo("token_usado", userId, Motivo.TOKEN_USADO, MENSAJE_TOKEN_USADO);
        }

        usuario.setContrasena(passwordEncoder.encode(nuevaContrasena));
        userRepository.save(usuario);
        // La fecha_uso recién guardada invalida los JWT emitidos antes (cierra las sesiones abiertas)
        invalidacionSesiones.alRestablecerContrasena(userId);
        RegistroOperacion.info(log, MODULO, OPERACION_RESTABLECER, "exito", userId);
    }

    private RecuperacionContrasenaException rechazo(String resultado, Integer userId, Motivo motivo, String mensaje) {
        RegistroOperacion.warn(log, MODULO, OPERACION_RESTABLECER, resultado, userId);
        return new RecuperacionContrasenaException(motivo, mensaje);
    }

    private String generarToken() {
        byte[] bytes = new byte[BYTES_TOKEN];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * SHA-256 en hexadecimal: es lo único que se guarda del token
     */
    static String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no está disponible en la JVM", e);
        }
    }

    private static String cuerpoCorreo(Usuarios usuario, String enlace) {
        String nombre = usuario.getNombre() == null ? "" : " " + usuario.getNombre().trim();
        return "Hola" + nombre + ":\n\n"
                + "Recibimos una solicitud para restablecer la contraseña de tu cuenta en Conecta Emprende.\n"
                + "Para crear una nueva contraseña, abre el siguiente enlace:\n\n"
                + enlace + "\n\n"
                + "El enlace vence en " + TokenRestablecimientoContrasena.VIGENCIA.toMinutes()
                + " minutos y solo puede usarse una vez.\n"
                + "Si no solicitaste este cambio, ignora este correo: tu contraseña actual seguirá funcionando.\n\n"
                + "Equipo Conecta Emprende\n";
    }

    private static String quitarBarraFinal(String url) {
        String limpia = url == null ? "" : url.trim();
        while (limpia.endsWith("/")) {
            limpia = limpia.substring(0, limpia.length() - 1);
        }
        return limpia;
    }

    private record Emision(Usuarios usuario, String enlace) {
    }
}
