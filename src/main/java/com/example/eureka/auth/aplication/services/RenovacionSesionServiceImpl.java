package com.example.eureka.auth.aplication.services;

import com.example.eureka.auth.infrastructure.dto.response.SesionRenovadaDTO;
import com.example.eureka.auth.port.in.SesionService;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.logging.RegistroOperacion;
import com.example.eureka.shared.util.CustomUserDetails;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/**
 * Renueva el JWT antes de que venza (RF-39).
 * <ul>
 *   <li>El token entrante ya pasó por {@code JwtRequestFilter}: firma válida, no vencido, usuario activo y
 *       no invalidado por un restablecimiento de contraseña. Aquí se vuelven a comprobar la cuenta activa
 *       y la invalidación: un iat nuevo nunca debe "lavar" una sesión que se cerró al restablecer la
 *       contraseña.</li>
 *   <li>La sesión tiene una duración máxima desde el login ({@code app.sesiones.duracion-maxima}); el
 *       token renovado nunca vence después de ese límite. Así un token robado no se renueva para siempre.</li>
 * </ul>
 */
@Slf4j
@Service
public class RenovacionSesionServiceImpl implements SesionService {

    static final String MENSAJE_NO_RENOVABLE =
            "Tu sesión alcanzó su duración máxima y no se puede extender. Guarda tu trabajo e inicia sesión nuevamente.";

    private final JwtTokenUtil jwtTokenUtil;
    private final InvalidacionSesiones invalidacionSesiones;
    private final Clock clock;
    private final Duration duracionMaxima;

    public RenovacionSesionServiceImpl(JwtTokenUtil jwtTokenUtil, InvalidacionSesiones invalidacionSesiones,
                                       Clock clock,
                                       @Value("${app.sesiones.duracion-maxima:12h}") Duration duracionMaxima) {
        this.jwtTokenUtil = jwtTokenUtil;
        this.invalidacionSesiones = invalidacionSesiones;
        this.clock = clock;
        this.duracionMaxima = duracionMaxima;
    }

    @Override
    public SesionRenovadaDTO renovar(CustomUserDetails usuario, String tokenActual) {
        Integer idUsuario = usuario == null || usuario.getUsuario() == null ? null : usuario.getUsuario().getId();
        if (idUsuario == null || tokenActual == null || !usuario.isEnabled()) {
            RegistroOperacion.warn(log, "auth", "renovar_sesion", "rechazado_usuario_inactivo", idUsuario);
            throw new NoAutenticadoException("Debes iniciar sesión para acceder a este recurso");
        }
        Date emitido = jwtTokenUtil.getIssuedAtDateFromToken(tokenActual);
        if (invalidacionSesiones.tokenInvalidado(idUsuario, emitido == null ? null : emitido.toInstant())) {
            RegistroOperacion.warn(log, "auth", "renovar_sesion", "rechazado_sesion_invalidada", idUsuario);
            throw new NoAutenticadoException("Debes iniciar sesión para acceder a este recurso");
        }

        Instant ahora = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
        Instant inicio = jwtTokenUtil.getInicioSesion(tokenActual);
        if (inicio == null || inicio.isAfter(ahora)) {
            inicio = ahora;
        }
        Instant renovableHasta = inicio.plus(duracionMaxima);
        if (!ahora.isBefore(renovableHasta)) {
            RegistroOperacion.warn(log, "auth", "renovar_sesion", "rechazado_duracion_maxima", idUsuario);
            throw new BusinessException(HttpStatus.FORBIDDEN, CodigoError.SESION_NO_RENOVABLE, MENSAJE_NO_RENOVABLE);
        }
        Instant porVigencia = ahora.plus(JwtTokenUtil.VIGENCIA);
        Instant expira = porVigencia.isBefore(renovableHasta) ? porVigencia : renovableHasta;

        String token = jwtTokenUtil.generarTokenRenovado(usuario, inicio, ahora, expira);
        RegistroOperacion.info(log, "auth", "renovar_sesion", "exito", idUsuario);
        return new SesionRenovadaDTO(token, expira, inicio, renovableHasta);
    }
}
