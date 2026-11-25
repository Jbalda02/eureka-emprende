package com.example.eureka.auth.aplication.services;

import com.example.eureka.auth.port.out.ITokenRestablecimientoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Restablecer la contraseña cierra las sesiones abiertas: un JWT emitido ANTES del último
 * restablecimiento del usuario deja de valer, sin cambios de esquema. La referencia es la
 * {@code fecha_uso} más reciente de {@code tokens_restablecimiento_contrasena}, que se conserva
 * (solo se borran los tokens pendientes).
 *
 * <p><b>Granularidad.</b> El {@code iat} del JWT tiene precisión de segundos y {@code fecha_uso}, de
 * microsegundos. Un token es válido si {@code iat >= fecha_uso truncada al segundo}. Así el login que
 * el usuario hace justo después de restablecer nunca se rechaza, aunque caiga en el mismo segundo; a
 * cambio, un token emitido en ese mismo segundo pero antes del restablecimiento seguiría valiendo
 * (ventana de menos de 1 s).
 *
 * <p><b>Costo.</b> La consulta usa el índice por usuario y su resultado se guarda en memoria durante
 * {@code app.sesiones.cache-ttl} (30 s por defecto). Al restablecer, la entrada del usuario se borra al
 * confirmarse la transacción, así que en esta instancia el cierre de sesiones es inmediato. Con varias
 * instancias del backend, las demás tardarían como máximo ese TTL.
 */
@Component
public class InvalidacionSesiones {

    /** Por encima de este tamaño el caché se vacía: acota la memoria (hay pocos usuarios activos a la vez) */
    static final int MAXIMO_ENTRADAS = 10_000;

    private final ITokenRestablecimientoRepository tokenRepository;
    private final Clock clock;
    private final Duration ttl;
    private final Map<Integer, Entrada> cache = new ConcurrentHashMap<>();

    public InvalidacionSesiones(ITokenRestablecimientoRepository tokenRepository, Clock clock,
                                @Value("${app.sesiones.cache-ttl:30s}") Duration ttl) {
        this.tokenRepository = tokenRepository;
        this.clock = clock;
        this.ttl = ttl;
    }

    /**
     * true si el token se emitió antes del último restablecimiento de contraseña del usuario
     */
    public boolean tokenInvalidado(Integer idUsuario, Instant emitidoEn) {
        if (idUsuario == null) {
            return false;
        }
        Instant ultimo = ultimoRestablecimiento(idUsuario);
        if (ultimo == null) {
            return false;
        }
        // Sin iat no se puede saber si es anterior: se rechaza
        return emitidoEn == null || emitidoEn.isBefore(ultimo.truncatedTo(ChronoUnit.SECONDS));
    }

    /**
     * Llamar al restablecer la contraseña, dentro de la transacción: la entrada en caché se borra
     * cuando se confirma, para que la siguiente petición lea la fecha nueva
     */
    public void alRestablecerContrasena(Integer idUsuario) {
        if (idUsuario == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cache.remove(idUsuario);
                }
            });
        } else {
            cache.remove(idUsuario);
        }
    }

    private Instant ultimoRestablecimiento(Integer idUsuario) {
        Instant ahora = clock.instant();
        Entrada entrada = cache.get(idUsuario);
        if (entrada != null && ahora.isBefore(entrada.venceEn())) {
            return entrada.ultimoRestablecimiento();
        }
        Instant ultimo = tokenRepository.ultimoRestablecimiento(idUsuario);
        if (cache.size() >= MAXIMO_ENTRADAS) {
            cache.clear();
        }
        cache.put(idUsuario, new Entrada(ultimo, ahora.plus(ttl)));
        return ultimo;
    }

    private record Entrada(Instant ultimoRestablecimiento, Instant venceEn) {
    }
}
