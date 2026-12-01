package com.example.eureka.ia.application.service;

import com.example.eureka.consentimiento.domain.model.AlcanceConsentimiento;
import com.example.eureka.consentimiento.port.in.ConsentimientoIaService;
import com.example.eureka.ia.domain.model.ConsumoIa;
import com.example.eureka.ia.domain.model.ContextoUsuarioIa;
import com.example.eureka.ia.domain.model.HitoIa;
import com.example.eureka.ia.domain.model.ModuloIa;
import com.example.eureka.ia.domain.model.OrigenRespuestaIa;
import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.ProveedorIaException;
import com.example.eureka.ia.domain.model.RespuestaProveedorIa;
import com.example.eureka.ia.domain.model.ResultadoIa;
import com.example.eureka.ia.domain.model.SolicitudAsistenteIa;
import com.example.eureka.ia.domain.model.SolicitudRoadmapIa;
import com.example.eureka.ia.domain.model.TipoFallaIa;
import com.example.eureka.ia.domain.service.ValidadorPlanRoadmap;
import com.example.eureka.ia.infrastructure.adapter.PlantillaProveedorIa;
import com.example.eureka.ia.port.in.ServicioIa;
import com.example.eureka.ia.port.out.IConsumoIaRepository;
import com.example.eureka.ia.port.out.ProveedorIa;
import com.example.eureka.shared.logging.RegistroOperacion;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Orquesta cada uso de IA (T5.1, T5.6): consentimiento, proveedor con tiempo límite, plantilla de respaldo,
 * log y registro de consumo. Ver {@link ServicioIa}.
 */
@Slf4j
@Service
public class ServicioIaImpl implements ServicioIa {

    static final String OPERACION_ROADMAP = "generar_roadmap";
    static final String OPERACION_ASISTENTE = "responder_asistente";
    /** Largo máximo de una respuesta del asistente que se guarda (la columna admite 8000) */
    static final int LARGO_MAXIMO_RESPUESTA = 4000;

    private final ProveedorIa proveedor;
    private final PlantillaProveedorIa plantilla;
    private final ConsentimientoIaService consentimientoIaService;
    private final IConsumoIaRepository consumos;
    private final ExecutorService ejecutor;
    private final Clock clock;
    private final Duration tiempoLimite;

    public ServicioIaImpl(ProveedorIa proveedor, PlantillaProveedorIa plantilla,
                          ConsentimientoIaService consentimientoIaService, IConsumoIaRepository consumos,
                          @Qualifier("ejecutorIa") ExecutorService ejecutor, Clock clock,
                          @Value("${app.ia.timeout-segundos:10}") int timeoutSegundos) {
        this.proveedor = proveedor;
        this.plantilla = plantilla;
        this.consentimientoIaService = consentimientoIaService;
        this.consumos = consumos;
        this.ejecutor = ejecutor;
        this.clock = clock;
        this.tiempoLimite = Duration.ofSeconds(Math.max(1, timeoutSegundos));
    }

    @Override
    public ResultadoIa<PlanRoadmapIa> generarRoadmap(Integer idUsuarioTitular, SolicitudRoadmapIa solicitud) {
        Set<String> hitosValidos = solicitud.hitos().stream().map(HitoIa::codigo).collect(Collectors.toSet());
        Integer idEmprendimiento = solicitud.contexto() == null ? null : solicitud.contexto().idEmprendimiento();
        return ejecutar(new Uso(ModuloIa.ROADMAP, OPERACION_ROADMAP, AlcanceConsentimiento.ROADMAP, idUsuarioTitular,
                        idEmprendimiento, SolicitudRoadmapIa.FUENTES),
                p -> p.generarRoadmap(solicitud),
                plan -> ValidadorPlanRoadmap.sanear(plan, hitosValidos));
    }

    @Override
    public ResultadoIa<String> responderAsistente(Integer idUsuario, Integer idEmprendimiento,
                                                  SolicitudAsistenteIa solicitud) {
        return ejecutar(new Uso(ModuloIa.ASISTENTE, OPERACION_ASISTENTE, AlcanceConsentimiento.ASISTENTE, idUsuario,
                        idEmprendimiento, ContextoUsuarioIa.FUENTES),
                p -> p.responderAsistente(solicitud),
                ServicioIaImpl::validarTexto);
    }

    // ---------------------------------------------------------------- flujo común

    private record Uso(ModuloIa modulo, String operacion, AlcanceConsentimiento alcance, Integer idUsuario,
                       Integer idEmprendimiento, String fuentes) {
    }

    private <T> ResultadoIa<T> ejecutar(Uso uso, Function<ProveedorIa, RespuestaProveedorIa<T>> llamada,
                                        UnaryOperator<T> validar) {
        // RF-38 / RNF-16: ANTES de armar cualquier petición; si falla (403), no sale ningún dato
        consentimientoIaService.exigirConsentimientoVigente(uso.idUsuario(), uso.alcance(), uso.operacion());
        long inicio = System.nanoTime();

        if (!proveedor.esExterno()) {
            RespuestaProveedorIa<T> respuesta = llamada.apply(proveedor);
            registrar(uso, ConsumoIa.RESULTADO_PLANTILLA, proveedor.nombre(), respuesta, null, inicio, null);
            return new ResultadoIa<>(validar.apply(respuesta.contenido()), OrigenRespuestaIa.PLANTILLA, false, null,
                    null, proveedor.nombre(), respuesta.modelo());
        }

        ProveedorIaException falla;
        try {
            RespuestaProveedorIa<T> respuesta = conTiempoLimite(() -> llamada.apply(proveedor));
            T contenido = validar.apply(respuesta.contenido());
            registrar(uso, ConsumoIa.RESULTADO_EXITO, proveedor.nombre(), respuesta, null, inicio, null);
            return new ResultadoIa<>(contenido, OrigenRespuestaIa.IA, false, null, null, proveedor.nombre(),
                    respuesta.modelo() == null ? proveedor.modelo() : respuesta.modelo());
        } catch (ProveedorIaException e) {
            falla = e;
        } catch (RuntimeException e) {
            falla = new ProveedorIaException(TipoFallaIa.ERROR_INESPERADO, false, e.getClass().getSimpleName(), e);
        }

        // RF-15 / RNF-04: la operación sigue con la plantilla base y se marca como degradada
        RespuestaProveedorIa<T> base = llamada.apply(plantilla);
        RespuestaProveedorIa<T> intento = new RespuestaProveedorIa<>(null, proveedor.modelo(), null, null);
        registrar(uso, ConsumoIa.RESULTADO_DEGRADADO, proveedor.nombre(), intento, falla.getTipo(), inicio,
                falla.getMessage() + " reintentable=" + falla.isReintentable());
        return new ResultadoIa<>(validar.apply(base.contenido()), OrigenRespuestaIa.PLANTILLA, true, falla.getTipo(),
                falla.getTipo().mensajeContingencia(uso.modulo()), plantilla.nombre(), base.modelo());
    }

    private interface Llamada<R> {
        R ejecutar();
    }

    /** Ejecuta en otro hilo y espera a lo sumo AI_TIMEOUT_SEGUNDOS; el correlationId viaja al hilo (RNF-15) */
    private <R> R conTiempoLimite(Llamada<R> llamada) {
        Map<String, String> contexto = MDC.getCopyOfContextMap();
        Future<R> futuro;
        try {
            futuro = ejecutor.submit(() -> {
                if (contexto != null) {
                    MDC.setContextMap(contexto);
                }
                try {
                    return llamada.ejecutar();
                } finally {
                    MDC.clear();
                }
            });
        } catch (RejectedExecutionException e) {
            throw new ProveedorIaException(TipoFallaIa.NO_DISPONIBLE, true, "No hay hilos disponibles para la IA", e);
        }
        try {
            return futuro.get(tiempoLimite.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            futuro.cancel(true);
            throw new ProveedorIaException(TipoFallaIa.TIEMPO_AGOTADO, true,
                    "Sin respuesta en " + tiempoLimite.toSeconds() + " s", e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof ProveedorIaException falla) {
                throw falla;
            }
            Throwable causa = e.getCause() == null ? e : e.getCause();
            throw new ProveedorIaException(TipoFallaIa.ERROR_INESPERADO, false, causa.getClass().getSimpleName(), causa);
        } catch (InterruptedException e) {
            futuro.cancel(true);
            Thread.currentThread().interrupt();
            throw new ProveedorIaException(TipoFallaIa.TIEMPO_AGOTADO, false, "Espera interrumpida", e);
        }
    }

    private static String validarTexto(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new ProveedorIaException(TipoFallaIa.RESPUESTA_INVALIDA, false, "Respuesta vacía");
        }
        String limpio = texto.trim();
        return limpio.length() <= LARGO_MAXIMO_RESPUESTA ? limpio : limpio.substring(0, LARGO_MAXIMO_RESPUESTA);
    }

    // ---------------------------------------------------------------- log y consumo (RNF-15, RF-33, RNF-05)

    private void registrar(Uso uso, String resultado, String nombreProveedor, RespuestaProveedorIa<?> respuesta,
                           TipoFallaIa motivo, long inicio, String detalleFalla) {
        long latenciaMs = Duration.ofNanos(System.nanoTime() - inicio).toMillis();
        String detalle = "proveedor=" + nombreProveedor + " modelo=" + valor(respuesta.modelo())
                + " latenciaMs=" + latenciaMs + " tokensEntrada=" + valor(respuesta.tokensEntrada())
                + " tokensSalida=" + valor(respuesta.tokensSalida()) + " emprendimientoId=" + valor(uso.idEmprendimiento())
                + " motivo=" + valor(motivo) + " fuentes=" + uso.fuentes()
                + (detalleFalla == null ? "" : " detalle=\"" + detalleFalla + "\"");
        if (ConsumoIa.RESULTADO_DEGRADADO.equals(resultado)) {
            RegistroOperacion.warn(log, "ia", uso.operacion(), resultado, uso.idUsuario(), detalle);
        } else {
            RegistroOperacion.info(log, "ia", uso.operacion(), resultado, uso.idUsuario(), detalle);
        }
        try {
            ConsumoIa consumo = new ConsumoIa();
            consumo.setIdUsuario(uso.idUsuario());
            consumo.setIdEmprendimiento(uso.idEmprendimiento());
            consumo.setModulo(uso.modulo());
            consumo.setOperacion(uso.operacion());
            consumo.setProveedor(nombreProveedor);
            consumo.setModelo(respuesta.modelo());
            consumo.setResultado(resultado);
            consumo.setMotivoDegradacion(motivo == null ? null : motivo.name());
            consumo.setTokensEntrada(entero(respuesta.tokensEntrada()));
            consumo.setTokensSalida(entero(respuesta.tokensSalida()));
            consumo.setLatenciaMs((int) Math.min(Integer.MAX_VALUE, latenciaMs));
            consumo.setFuentes(uso.fuentes());
            consumo.setFecha(Instant.now(clock));
            consumos.save(consumo);
        } catch (RuntimeException e) {
            // El registro de consumo no debe tumbar la operación del usuario
            RegistroOperacion.warn(log, "ia", "registrar_consumo", "error", uso.idUsuario(),
                    "causa=" + e.getClass().getSimpleName());
        }
    }

    private static Integer entero(Long valor) {
        return valor == null ? null : (int) Math.min(Integer.MAX_VALUE, valor);
    }

    private static Object valor(Object valor) {
        return valor == null ? "-" : valor;
    }
}
