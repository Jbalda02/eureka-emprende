package com.example.eureka.auth.aplication.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Límite de frecuencia de POST /v1/auth/recuperar-contrasena, en memoria, por correo y por IP, con
 * ventana deslizante. Evita que alguien inunde de correos a un usuario o use el endpoint para enviar
 * correos en masa. Al superarlo el controlador responde lo mismo (200 neutro) pero no envía correo.
 *
 * <p>Solo cuentan las solicitudes aceptadas: las rechazadas no alargan el bloqueo. El correo se
 * normaliza (minúsculas, sin espacios) para que "Ana@x" y "ana@x " compartan el límite. Los contadores
 * se pierden al reiniciar y no se comparten entre instancias; con una sola instancia basta.
 *
 * <p>Propiedades ({@code app.recuperacion.limite.*}): {@code por-correo} (3), {@code por-ip} (10),
 * {@code ventana} (15m) y {@code maximo-claves} (10000). Un valor 0 o negativo en por-correo o por-ip
 * desactiva ese límite.
 */
@Component
public class LimiteSolicitudesRecuperacion {

    private final Clock clock;
    private final int maximoPorCorreo;
    private final int maximoPorIp;
    private final Duration ventana;
    private final int maximoClaves;
    private final Map<String, Deque<Instant>> porCorreo = new ConcurrentHashMap<>();
    private final Map<String, Deque<Instant>> porIp = new ConcurrentHashMap<>();

    public LimiteSolicitudesRecuperacion(Clock clock,
                                         @Value("${app.recuperacion.limite.por-correo:3}") int maximoPorCorreo,
                                         @Value("${app.recuperacion.limite.por-ip:10}") int maximoPorIp,
                                         @Value("${app.recuperacion.limite.ventana:15m}") Duration ventana,
                                         @Value("${app.recuperacion.limite.maximo-claves:10000}") int maximoClaves) {
        this.clock = clock;
        this.maximoPorCorreo = maximoPorCorreo;
        this.maximoPorIp = maximoPorIp;
        this.ventana = ventana;
        this.maximoClaves = maximoClaves;
    }

    /**
     * true si la solicitud puede seguir (y queda contada); false si supera alguno de los dos límites
     */
    public synchronized boolean permitir(String correo, String ip) {
        Instant ahora = clock.instant();
        Instant desde = ahora.minus(ventana);
        String claveCorreo = correo == null ? "" : correo.trim().toLowerCase(Locale.ROOT);
        String claveIp = ip == null ? "" : ip;

        if ((!porCorreo.containsKey(claveCorreo) && !hayEspacio(porCorreo))
                || (!porIp.containsKey(claveIp) && !hayEspacio(porIp))) {
            // Demasiadas claves distintas aun después de limpiar: no se envía nada (falla de forma segura)
            return false;
        }

        Deque<Instant> deCorreo = porCorreo.computeIfAbsent(claveCorreo, k -> new ArrayDeque<>());
        Deque<Instant> deIp = porIp.computeIfAbsent(claveIp, k -> new ArrayDeque<>());
        descartarAntiguas(deCorreo, desde);
        descartarAntiguas(deIp, desde);

        if (excede(deCorreo, maximoPorCorreo) || excede(deIp, maximoPorIp)) {
            return false;
        }
        deCorreo.addLast(ahora);
        deIp.addLast(ahora);
        return true;
    }

    private boolean hayEspacio(Map<String, Deque<Instant>> contadores) {
        if (contadores.size() < maximoClaves) {
            return true;
        }
        Instant desde = clock.instant().minus(ventana);
        contadores.values().forEach(marcas -> descartarAntiguas(marcas, desde));
        contadores.values().removeIf(Deque::isEmpty);
        return contadores.size() < maximoClaves;
    }

    private static boolean excede(Deque<Instant> marcas, int maximo) {
        return maximo > 0 && marcas.size() >= maximo;
    }

    private static void descartarAntiguas(Deque<Instant> marcas, Instant desde) {
        while (!marcas.isEmpty() && !marcas.peekFirst().isAfter(desde)) {
            marcas.pollFirst();
        }
    }
}
