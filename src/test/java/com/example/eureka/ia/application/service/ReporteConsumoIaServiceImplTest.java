package com.example.eureka.ia.application.service;

import com.example.eureka.ia.infrastructure.dto.response.ReporteConsumoIaDTO;
import com.example.eureka.ia.port.out.IConsumoIaRepository;
import com.example.eureka.ia.port.out.IConsumoIaRepository.ConsumoAgrupadoIa;
import com.example.eureka.ia.port.out.ProveedorIa;
import com.example.eureka.shared.exception.DatosInvalidosException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Reporte de consumo de IA y costo estimado para el administrador (RF-33) */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReporteConsumoIaServiceImplTest {

    /** 15 de diciembre de 2026, 15:00 en Guayaquil (UTC-5) */
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-15T20:00:00Z"), ZoneOffset.UTC);

    @Mock
    private IConsumoIaRepository consumos;
    @Mock
    private ProveedorIa proveedor;

    private ReporteConsumoIaServiceImpl servicio;

    @BeforeEach
    void setUp() {
        when(proveedor.nombre()).thenReturn("anthropic");
        when(proveedor.modelo()).thenReturn("claude-haiku-5-5");
        when(proveedor.esExterno()).thenReturn(true);
        when(consumos.contarUsuarios(any(), any())).thenReturn(3L);
        servicio = new ReporteConsumoIaServiceImpl(consumos, proveedor, "", "America/Guayaquil", RELOJ);
    }

    @Test
    void sinFechasSonLosUltimos30DiasEnLaZonaDelReporte() {
        when(consumos.agruparConsumo(any(), any(), anyString())).thenReturn(List.of());

        ReporteConsumoIaDTO r = servicio.reporte(null, null);

        assertThat(r.hasta()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(r.desde()).isEqualTo(LocalDate.of(2026, 11, 16));
        assertThat(r.dias()).isEqualTo(30);
        // Un día por fila aunque no haya consumo (el gráfico no tiene huecos)
        assertThat(r.porDia()).hasSize(30).allSatisfy(d -> assertThat(d.llamadas()).isZero());
        ArgumentCaptor<Instant> desde = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> hasta = ArgumentCaptor.forClass(Instant.class);
        verify(consumos).agruparConsumo(desde.capture(), hasta.capture(), eq("America/Guayaquil"));
        assertThat(desde.getValue()).isEqualTo(Instant.parse("2026-11-16T05:00:00Z"));
        assertThat(hasta.getValue()).isEqualTo(Instant.parse("2026-12-16T05:00:00Z"));
    }

    @Test
    void sumaTokensYEstimaElCostoPorModeloModuloYDia() {
        when(consumos.agruparConsumo(any(), any(), anyString())).thenReturn(List.of(
                fila("2026-12-14", "ROADMAP", "anthropic", "claude-haiku-5-5", "exito", 2, 5_000, 6_000),
                fila("2026-12-15", "ASISTENTE", "anthropic", "claude-haiku-5-5", "exito", 10, 14_000, 3_000),
                fila("2026-12-15", "ROADMAP", "anthropic", "claude-opus-5-5", "exito", 1, 2_000, 1_000),
                fila("2026-12-15", "ROADMAP", "anthropic", "claude-haiku-5-5", "degradado", 1, 0, 0),
                fila("2026-12-15", "ASISTENTE", "plantilla", "plantilla", "plantilla", 4, 0, 0)));

        ReporteConsumoIaDTO r = servicio.reporte(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 15));

        // Haiku: (19 000 × 0,10 + 9 000 × 0,50) / 1e6 = 0,0064; Opus: (2 000 × 4 + 1 000 × 20) / 1e6 = 0,028
        assertThat(r.totales().costoEstimado()).isEqualByComparingTo("0.0344");
        assertThat(r.totales().llamadas()).isEqualTo(18);
        assertThat(r.totales().exitosas()).isEqualTo(13);
        assertThat(r.totales().degradadas()).isEqualTo(1);
        assertThat(r.totales().plantilla()).isEqualTo(4);
        assertThat(r.totales().tokensEntrada()).isEqualTo(21_000);
        assertThat(r.totales().tokensSalida()).isEqualTo(10_000);
        assertThat(r.totales().usuarios()).isEqualTo(3);
        assertThat(r.totales().modelosSinPrecio()).isFalse();
        // Promedio solo sobre las llamadas exitosas al proveedor externo (13)
        assertThat(r.totales().costoPromedioPorLlamada()).isEqualByComparingTo("0.002646");
        // 0,0344 en 2 días → 0,0172 por día → 0,516 en 30 días
        assertThat(r.totales().proyeccionMensual()).isEqualByComparingTo("0.516");

        assertThat(r.porModulo()).extracting(ReporteConsumoIaDTO.GrupoDTO::modulo)
                .containsExactlyInAnyOrder("ROADMAP", "ASISTENTE");
        assertThat(r.porModelo().get(0).modelo()).isEqualTo("claude-opus-5-5"); // el más caro primero
        assertThat(r.porModelo()).filteredOn(m -> "plantilla".equals(m.proveedor()))
                .singleElement().satisfies(m -> {
                    assertThat(m.costoEstimado()).isEqualByComparingTo("0");
                    assertThat(m.precio()).isNull();
                });
        assertThat(r.porDia()).hasSize(2);
        assertThat(r.porDia().get(0).llamadas()).isEqualTo(2);
        assertThat(r.porDia().get(1).llamadas()).isEqualTo(16);

        assertThat(r.modeloActivo().modelo()).isEqualTo("claude-haiku-5-5");
        assertThat(r.modeloActivo().precio().salidaPorMillon()).isEqualByComparingTo("0.50");
        assertThat(r.moneda()).isEqualTo("USD");
    }

    @Test
    void unModeloSinPrecioNoSumaCostoYSeAvisa() {
        when(consumos.agruparConsumo(any(), any(), anyString())).thenReturn(List.of(
                fila("2026-12-15", "ASISTENTE", "openai", "gpt-desconocido", "exito", 1, 1_000, 1_000)));

        ReporteConsumoIaDTO r = servicio.reporte(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 15));

        assertThat(r.totales().costoEstimado()).isEqualByComparingTo("0");
        assertThat(r.totales().modelosSinPrecio()).isTrue();
        assertThat(r.porModelo().get(0).precio()).isNull();
    }

    @Test
    void rangoInvalidoDa400SinConsultar() {
        assertThatThrownBy(() -> servicio.reporte(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> servicio.reporte(LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 15)))
                .isInstanceOf(DatosInvalidosException.class);
        verify(consumos, never()).agruparConsumo(any(), any(), anyString());
    }

    private static ConsumoAgrupadoIa fila(String dia, String modulo, String proveedor, String modelo,
                                          String resultado, long llamadas, long entrada, long salida) {
        return new ConsumoAgrupadoIa() {
            public String getDia() { return dia; }
            public String getModulo() { return modulo; }
            public String getProveedor() { return proveedor; }
            public String getModelo() { return modelo; }
            public String getResultado() { return resultado; }
            public Long getLlamadas() { return llamadas; }
            public Long getTokensEntrada() { return entrada; }
            public Long getTokensSalida() { return salida; }
        };
    }
}
