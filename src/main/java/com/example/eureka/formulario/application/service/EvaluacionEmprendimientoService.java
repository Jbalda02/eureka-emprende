package com.example.eureka.formulario.application.service;

import com.example.eureka.autoevaluacion.domain.model.Respuesta;
import com.example.eureka.autoevaluacion.domain.service.PromedioValoracion;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.domain.model.OpcionRespuesta;
import com.example.eureka.formulario.infrastructure.dto.response.OpcionRespuestaRequestDTO;
import com.example.eureka.metricas.port.in.MetricasPreguntaService;
import com.example.eureka.notificacion.port.in.NotificacionService;
import com.example.eureka.parametros.domain.model.UmbralAutoevaluacion;
import com.example.eureka.parametros.port.in.ParametrosService;
import com.example.eureka.shared.logging.RegistroOperacion;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Procesa una valoración recién guardada: métricas por pregunta y, si su promedio en estrellas queda por
 * debajo del umbral configurado (RF-10, RF-11b), notifica al dueño para que haga su autoevaluación,
 * enlazada a esta valoración. Las autoevaluaciones no disparan nada.
 */
@Slf4j
@Service
public class EvaluacionEmprendimientoService {

    static final String MODULO = "autoevaluacion";
    static final String TITULO = "Autoevaluación requerida";

    private final MetricasPreguntaService metricasPreguntaService;
    private final NotificacionService notificacionService;
    private final ParametrosService parametrosService;

    public EvaluacionEmprendimientoService(MetricasPreguntaService metricasPreguntaService,
                                           NotificacionService notificacionService,
                                           ParametrosService parametrosService) {
        this.metricasPreguntaService = metricasPreguntaService;
        this.notificacionService = notificacionService;
        this.parametrosService = parametrosService;
    }

    public void procesarEvaluacion(Emprendimientos emp,
                                   List<OpcionRespuesta> respuestasGuardadas,
                                   Respuesta cabeceraValoracion,
                                   List<OpcionRespuestaRequestDTO> requests) {

        if (emp == null || respuestasGuardadas == null || respuestasGuardadas.isEmpty() || cabeceraValoracion == null) {
            return;
        }
        // Solo las valoraciones de un visitante (servicio o producto); nunca una autoevaluación
        String tipo = requests == null || requests.isEmpty() ? null : requests.get(0).getTipoFormulario();
        if (Boolean.TRUE.equals(cabeceraValoracion.getEsAutoEvaluacion())
                || !OpcionRespuestaServiceImpl.TIPOS_VALORACION.contains(tipo)) {
            return;
        }

        // Métricas
        metricasPreguntaService.procesarValoracionPorPreguntas(emp, respuestasGuardadas);

        String detalle = "emprendimientoId=" + emp.getId() + " valoracionId=" + cabeceraValoracion.getId();
        Optional<BigDecimal> promedio = PromedioValoracion.calcular(respuestasGuardadas);
        if (promedio.isEmpty()) {
            RegistroOperacion.info(log, MODULO, "evaluar_disparo", "sin_promedio", null, detalle);
            return;
        }
        BigDecimal umbral = parametrosService.umbralAutoevaluacion();
        detalle += " promedio=" + promedio.get().toPlainString() + " umbral=" + umbral.toPlainString();
        if (!UmbralAutoevaluacion.debeSolicitarAutoevaluacion(promedio.get(), umbral)) {
            RegistroOperacion.info(log, MODULO, "evaluar_disparo", "sin_notificar", null, detalle);
            return;
        }

        BigDecimal promedioMostrado = promedio.get().setScale(2, RoundingMode.HALF_UP);
        String mensaje = "El emprendimiento " + emp.getNombreComercial()
                + " recibió una valoración con promedio " + promedioMostrado.toPlainString()
                + " (por debajo del umbral " + umbral.toPlainString()
                + "). Realiza una autoevaluación para identificar qué mejorar.";
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("idValoracion", cabeceraValoracion.getId());
        metadata.put("promedio", promedioMostrado);
        metadata.put("umbral", umbral);
        metadata.put("canalOrigen", cabeceraValoracion.getCanalOrigen());

        notificacionService.crearSolicitudAutoevaluacion(
                emp.getUsuarios().getId(),
                TITULO,
                mensaje,
                cabeceraValoracion.getId(),
                emp.getId(),
                metadata
        );
        RegistroOperacion.info(log, MODULO, "evaluar_disparo", "notificada", null, detalle);
    }
}
