package com.example.eureka.ia.infrastructure.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Consumo de IA y costo estimado para el panel de administración (RF-33). Contrato: docs/api/consumo-ia.md.
 * Los costos son estimaciones con la tabla de precios configurada (AI_PRECIOS), en USD.
 */
public record ReporteConsumoIaDTO(LocalDate desde, LocalDate hasta, int dias, String moneda,
                                  ModeloActivoDTO modeloActivo, TotalesDTO totales, List<GrupoDTO> porModulo,
                                  List<ModeloDTO> porModelo, List<DiaDTO> porDia,
                                  List<PrecioDTO> preciosReferencia) {

    /** Proveedor y modelo configurados ahora, con su precio si se conoce */
    public record ModeloActivoDTO(String proveedor, String modelo, boolean externo, PrecioDTO precio) {
    }

    /**
     * @param costoPromedioPorLlamada costo de las llamadas al proveedor externo / número de esas llamadas
     * @param proyeccionMensual       costo promedio por día del rango × 30
     * @param modelosSinPrecio        hay consumo de modelos sin precio en la tabla: el costo es un mínimo
     */
    public record TotalesDTO(long llamadas, long exitosas, long degradadas, long plantilla, long tokensEntrada,
                             long tokensSalida, BigDecimal costoEstimado, BigDecimal costoPromedioPorLlamada,
                             BigDecimal proyeccionMensual, long usuarios, boolean modelosSinPrecio) {
    }

    /** Consumo de un módulo (ROADMAP o ASISTENTE) */
    public record GrupoDTO(String modulo, long llamadas, long tokensEntrada, long tokensSalida,
                           BigDecimal costoEstimado) {
    }

    public record ModeloDTO(String proveedor, String modelo, long llamadas, long tokensEntrada, long tokensSalida,
                            BigDecimal costoEstimado, PrecioDTO precio) {
    }

    /** Un día del rango, aunque no haya consumo (para el gráfico) */
    public record DiaDTO(LocalDate fecha, long llamadas, long tokensEntrada, long tokensSalida,
                         BigDecimal costoEstimado) {
    }

    /** USD por millón de tokens */
    public record PrecioDTO(String modelo, BigDecimal entradaPorMillon, BigDecimal salidaPorMillon) {
    }
}
