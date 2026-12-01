package com.example.eureka.parametros.port.in;

import com.example.eureka.parametros.infrastructure.dto.response.UmbralAutoevaluacionDTO;

import java.math.BigDecimal;

/** Parámetros configurables por el ADMINISTRADOR (RF-11b). Contrato: docs/api/autoevaluacion.md */
public interface ParametrosService {

    /** Umbral vigente; si la fila falta o su valor es ilegible, el valor por defecto 2.0 */
    BigDecimal umbralAutoevaluacion();

    UmbralAutoevaluacionDTO obtenerUmbral();

    /**
     * @throws com.example.eureka.shared.exception.DatosInvalidosException 400 fuera de [1.0, 5.0] o con más
     *                                                                     de un decimal
     */
    UmbralAutoevaluacionDTO actualizarUmbral(java.math.BigDecimal umbral, Integer idAdministrador);
}
