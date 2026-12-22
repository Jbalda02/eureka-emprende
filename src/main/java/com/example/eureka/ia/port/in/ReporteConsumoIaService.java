package com.example.eureka.ia.port.in;

import com.example.eureka.ia.infrastructure.dto.response.ReporteConsumoIaDTO;

import java.time.LocalDate;

/** Consumo de IA y costo estimado para el administrador (RF-33) */
public interface ReporteConsumoIaService {

    /**
     * Consumo entre dos días incluidos, en la zona horaria del reporte. Sin fechas: los últimos 30 días.
     * Rango inválido (desde posterior a hasta, o más de 366 días): 400 DATOS_INVALIDOS.
     */
    ReporteConsumoIaDTO reporte(LocalDate desde, LocalDate hasta);
}
