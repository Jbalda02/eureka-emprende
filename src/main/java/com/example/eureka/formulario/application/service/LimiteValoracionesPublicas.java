package com.example.eureka.formulario.application.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Límite de frecuencia de la valoración pública (con o sin QR), en memoria y con ventana deslizante, con el
 * mismo patrón que {@code LimiteSolicitudesRecuperacion}. Evita que alguien sin sesión inunde un
 * emprendimiento de valoraciones (y de notificaciones AUTOEVALUACION_REQUERIDA).
 * <ul>
 *   <li><b>Por IP</b>, generoso y en una ventana larga: en una feria muchos visitantes comparten la IP del
 *       wifi del evento. Por defecto 30 valoraciones cada 10 minutos.</li>
 *   <li><b>Por emprendimiento</b>, más estricto y en una ventana corta: por defecto 10 por minuto, sin
 *       importar la IP.</li>
 * </ul>
 * Solo cuentan las valoraciones aceptadas. Los contadores se pierden al reiniciar y no se comparten entre
 * instancias. Propiedades {@code app.valoraciones.limite.*}; un máximo 0 o negativo desactiva ese límite.
 */
@Component
public class LimiteValoracionesPublicas {

    private final Clock clock;
    private final int maximoPorIp;
    private final Duration ventanaIp;
    private final int maximoPorEmprendimiento;
    private final Duration ventanaEmprendimiento;
    private final int maximoClaves;
    private final Map<String, Deque<Instant>> porIp = new ConcurrentHashMap<>();
    private final Map<String, Deque<Instant>> porEmprendimiento = new ConcurrentHashMap<>();

    public LimiteValoracionesPublicas(Clock clock,
                                      @Value("${app.valoraciones.limite.por-ip:30}") int maximoPorIp,
                                      @Value("${app.valoraciones.limite.ventana-ip:10m}") Duration ventanaIp,
                                      @Value("${app.valoraciones.limite.por-emprendimiento:10}") int maximoPorEmprendimiento,
                                      @Value("${app.valoraciones.limite.ventana-emprendimiento:1m}") Duration ventanaEmprendimiento,
                                      @Value("${app.valoraciones.limite.maximo-claves:10000}") int maximoClaves) {
        this.clock = clock;
        this.maximoPorIp = maximoPorIp;
        this.ventanaIp = ventanaIp;
        this.maximoPorEmprendimiento = maximoPorEmprendimiento;
        this.ventanaEmprendimiento = ventanaEmprendimiento;
        this.maximoClaves = maximoClaves;
    }

    /** true si la valoración puede seguir (y queda contada); false si supera alguno de los dos límites */
    public synchronized boolean permitir(String ip, Integer idEmprendimiento) {
        Instant ahora = clock.instant();
        String claveIp = ip == null ? "" : ip;
        String claveEmprendimiento = String.valueOf(idEmprendimiento);

        if ((!porIp.containsKey(claveIp) && !hayEspacio(porIp, ventanaIp))
                || (!porEmprendimiento.containsKey(claveEmprendimiento)
                && !hayEspacio(porEmprendimiento, ventanaEmprendimiento))) {
            return false;
        }
        Deque<Instant> deIp = porIp.computeIfAbsent(claveIp, k -> new ArrayDeque<>());
        Deque<Instant> deEmprendimiento = porEmprendimiento.computeIfAbsent(claveEmprendimiento, k -> new ArrayDeque<>());
        descartarAntiguas(deIp, ahora.minus(ventanaIp));
        descartarAntiguas(deEmprendimiento, ahora.minus(ventanaEmprendimiento));

        if (excede(deIp, maximoPorIp) || excede(deEmprendimiento, maximoPorEmprendimiento)) {
            return false;
        }
        deIp.addLast(ahora);
        deEmprendimiento.addLast(ahora);
        return true;
    }

    private boolean hayEspacio(Map<String, Deque<Instant>> contadores, Duration ventana) {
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
