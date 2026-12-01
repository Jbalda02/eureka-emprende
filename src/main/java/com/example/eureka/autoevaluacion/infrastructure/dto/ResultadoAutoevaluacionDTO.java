package com.example.eureka.autoevaluacion.infrastructure.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Resultado interpretado de una autoevaluación (RF-08): puntaje por dimensión (los criterios en estrellas de
 * la valoración que la originó), etapa diagnosticada y principales brechas. Contrato:
 * docs/api/autoevaluacion.md, sección 2.
 */
public record ResultadoAutoevaluacionDTO(
        Integer idAutoevaluacion,
        Integer idEmprendimiento,
        String emprendimiento,
        LocalDateTime fechaAutoevaluacion,
        BigDecimal umbral,
        ValoracionOrigen valoracionOrigen,
        Etapa etapa,
        List<Dimension> dimensiones,
        List<Dimension> brechas,
        Recomendacion recomendacion,
        List<RespuestaPregunta> respuestas) {

    public record ValoracionOrigen(Integer idValoracion, String tipoFormulario, String canalOrigen,
                                   LocalDateTime fechaValoracion, BigDecimal promedio) {
    }

    public record Etapa(String codigo, String nombre, String descripcion) {
    }

    public record Dimension(Integer idPregunta, String dimension, Integer puntaje, Integer maximo,
                            BigDecimal porcentaje, boolean esBrecha) {
    }

    public record Recomendacion(Integer idPregunta, String pregunta, Integer puntaje, Integer maximo) {
    }

    public record RespuestaPregunta(Integer idPregunta, String pregunta, List<Opcion> opciones) {
    }

    public record Opcion(Integer idOpcion, String opcion) {
    }
}
