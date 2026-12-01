package com.example.eureka.autoevaluacion.domain.service;

import com.example.eureka.autoevaluacion.domain.model.Respuesta;
import com.example.eureka.autoevaluacion.infrastructure.dto.ResultadoAutoevaluacionDTO;
import com.example.eureka.autoevaluacion.infrastructure.dto.ResultadoAutoevaluacionDTO.Dimension;
import com.example.eureka.autoevaluacion.infrastructure.dto.ResultadoAutoevaluacionDTO.Etapa;
import com.example.eureka.autoevaluacion.infrastructure.dto.ResultadoAutoevaluacionDTO.Opcion;
import com.example.eureka.autoevaluacion.infrastructure.dto.ResultadoAutoevaluacionDTO.Recomendacion;
import com.example.eureka.autoevaluacion.infrastructure.dto.ResultadoAutoevaluacionDTO.RespuestaPregunta;
import com.example.eureka.autoevaluacion.infrastructure.dto.ResultadoAutoevaluacionDTO.ValoracionOrigen;
import com.example.eureka.entrepreneurship.domain.model.OpcionRespuesta;
import com.example.eureka.formulario.domain.model.Formulario;
import com.example.eureka.formulario.domain.model.FormularioPregunta;
import com.example.eureka.formulario.domain.model.Pregunta;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Cálculo del resultado de una autoevaluación (RF-08), sin acceso a la base. Las dimensiones son las
 * preguntas de estrellas de la valoración que originó la autoevaluación; es brecha la que tiene un puntaje
 * menor que el umbral. La etapa sale del promedio de esa valoración (ver {@link #etapa}).
 */
public final class ResultadoAutoevaluacionCalculator {

    /** Desde este promedio en estrellas la etapa es CONSOLIDADA */
    public static final BigDecimal LIMITE_CONSOLIDADA = new BigDecimal("4.0");

    static final Etapa CRITICA = new Etapa("CRITICA", "Crítica",
            "El promedio de la valoración está por debajo del umbral: hay que atender las brechas de inmediato.");
    static final Etapa EN_DESARROLLO = new Etapa("EN_DESARROLLO", "En desarrollo",
            "El promedio supera el umbral, pero hay criterios por mejorar.");
    static final Etapa CONSOLIDADA = new Etapa("CONSOLIDADA", "Consolidada",
            "La valoración es buena en general: conviene sostener lo que funciona.");

    private ResultadoAutoevaluacionCalculator() {
    }

    public static ResultadoAutoevaluacionDTO calcular(Respuesta autoevaluacion, List<OpcionRespuesta> respuestasAutoevaluacion,
                                                      Respuesta valoracion, List<OpcionRespuesta> respuestasValoracion,
                                                      BigDecimal umbral) {
        ValoracionOrigen origen = null;
        Etapa etapa = null;
        List<Dimension> dimensiones = List.of();
        List<Dimension> brechas = List.of();
        Recomendacion recomendacion = null;

        if (valoracion != null) {
            Optional<BigDecimal> promedio = PromedioValoracion.calcular(respuestasValoracion);
            origen = new ValoracionOrigen(valoracion.getId(), tipoFormulario(valoracion.getFormulario()),
                    valoracion.getCanalOrigen(), valoracion.getFechaRespuesta(),
                    promedio.map(p -> p.setScale(2, RoundingMode.HALF_UP)).orElse(null));
            etapa = promedio.map(p -> etapa(p, umbral)).orElse(null);
            dimensiones = dimensiones(respuestasValoracion, orden(valoracion.getFormulario()), umbral);
            brechas = dimensiones.stream().filter(Dimension::esBrecha)
                    .sorted(Comparator.comparing(Dimension::puntaje)).toList();
            recomendacion = recomendacion(respuestasValoracion);
        }

        return new ResultadoAutoevaluacionDTO(
                autoevaluacion.getId(),
                autoevaluacion.getEmprendimientos() == null ? null : autoevaluacion.getEmprendimientos().getId(),
                autoevaluacion.getEmprendimientos() == null ? null : autoevaluacion.getEmprendimientos().getNombreComercial(),
                autoevaluacion.getFechaRespuesta(),
                umbral,
                origen,
                etapa,
                dimensiones,
                brechas,
                recomendacion,
                respuestasPorPregunta(respuestasAutoevaluacion, orden(autoevaluacion.getFormulario())));
    }

    /** CRITICA si promedio &lt; umbral; EN_DESARROLLO si umbral &lt;= promedio &lt; 4.0; CONSOLIDADA si promedio &gt;= 4.0 */
    public static Etapa etapa(BigDecimal promedio, BigDecimal umbral) {
        if (promedio.compareTo(umbral) < 0) {
            return CRITICA;
        }
        return promedio.compareTo(LIMITE_CONSOLIDADA) < 0 ? EN_DESARROLLO : CONSOLIDADA;
    }

    private static List<Dimension> dimensiones(List<OpcionRespuesta> respuestas, Map<Long, Integer> orden,
                                               BigDecimal umbral) {
        Map<Long, OpcionRespuesta> porPregunta = new LinkedHashMap<>();
        respuestas.stream()
                .filter(r -> r.getValorescala() != null && PromedioValoracion.esPreguntaDeEstrellas(r.getPregunta()))
                .forEach(r -> porPregunta.putIfAbsent(r.getPregunta().getIdPregunta(), r));
        return porPregunta.values().stream()
                .sorted(porOrden(orden))
                .map(r -> {
                    Pregunta p = r.getPregunta();
                    int maximo = p.getNumeroRespuestas();
                    BigDecimal porcentaje = BigDecimal.valueOf(r.getValorescala() * 100L)
                            .divide(BigDecimal.valueOf(maximo), 1, RoundingMode.HALF_UP);
                    boolean brecha = BigDecimal.valueOf(r.getValorescala()).compareTo(umbral) < 0;
                    return new Dimension(p.getIdPregunta().intValue(), p.getPregunta(), r.getValorescala(), maximo,
                            porcentaje, brecha);
                })
                .toList();
    }

    private static Recomendacion recomendacion(List<OpcionRespuesta> respuestas) {
        return respuestas.stream()
                .filter(r -> r.getValorescala() != null && r.getPregunta() != null
                        && PromedioValoracion.TIPO_ESCALA.equalsIgnoreCase(r.getPregunta().getTipo())
                        && !PromedioValoracion.esPreguntaDeEstrellas(r.getPregunta()))
                .findFirst()
                .map(r -> new Recomendacion(r.getPregunta().getIdPregunta().intValue(), r.getPregunta().getPregunta(),
                        r.getValorescala(), r.getPregunta().getNumeroRespuestas()))
                .orElse(null);
    }

    private static List<RespuestaPregunta> respuestasPorPregunta(List<OpcionRespuesta> respuestas, Map<Long, Integer> orden) {
        Map<Long, List<OpcionRespuesta>> porPregunta = new LinkedHashMap<>();
        respuestas.stream().filter(r -> r.getPregunta() != null)
                .sorted(porOrden(orden))
                .forEach(r -> porPregunta.computeIfAbsent(r.getPregunta().getIdPregunta(), k -> new ArrayList<>()).add(r));
        List<RespuestaPregunta> resultado = new ArrayList<>();
        porPregunta.forEach((id, lista) -> resultado.add(new RespuestaPregunta(id.intValue(),
                lista.get(0).getPregunta().getPregunta(),
                lista.stream().map(OpcionRespuesta::getOpciones).filter(Objects::nonNull)
                        .map(o -> new Opcion(o.getIdOpcion().intValue(), o.getOpcion())).toList())));
        return resultado;
    }

    private static Comparator<OpcionRespuesta> porOrden(Map<Long, Integer> orden) {
        return Comparator.comparing((OpcionRespuesta r) -> orden.getOrDefault(r.getPregunta().getIdPregunta(), Integer.MAX_VALUE))
                .thenComparing(r -> r.getPregunta().getIdPregunta());
    }

    private static Map<Long, Integer> orden(Formulario formulario) {
        Map<Long, Integer> orden = new HashMap<>();
        if (formulario != null && formulario.getFormularioPreguntas() != null) {
            for (FormularioPregunta fp : formulario.getFormularioPreguntas()) {
                if (fp.getPregunta() != null && fp.getOrden() != null) {
                    orden.put(fp.getPregunta().getIdPregunta(), fp.getOrden());
                }
            }
        }
        return orden;
    }

    private static String tipoFormulario(Formulario formulario) {
        return formulario == null || formulario.getTipoFormulario() == null ? null : formulario.getTipoFormulario().getNombre();
    }
}
