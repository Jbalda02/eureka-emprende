package com.example.eureka.metricas.infrastructure.dto;

import com.example.eureka.entrepreneurship.domain.model.EmprendimientoMetricas;

/**
 * Valor de una métrica de un emprendimiento. Reemplaza a la entidad en las respuestas: serializar la
 * entidad intentaba recorrer sus relaciones perezosas (proxies de Hibernate) y respondía 500, además de
 * exponer el emprendimiento completo con su dueño (RNF-17)
 */
public record MetricaEmprendimientoDTO(Long id, Integer idEmprendimiento, Integer idMetrica, String metrica,
                                       String valor) {

    public static MetricaEmprendimientoDTO de(EmprendimientoMetricas entidad) {
        return new MetricaEmprendimientoDTO(entidad.getId(),
                entidad.getEmprendimiento() == null ? null : entidad.getEmprendimiento().getId(),
                entidad.getMetrica() == null ? null : entidad.getMetrica().getId(),
                entidad.getMetrica() == null ? null : entidad.getMetrica().getMetrica(),
                entidad.getValor());
    }
}
