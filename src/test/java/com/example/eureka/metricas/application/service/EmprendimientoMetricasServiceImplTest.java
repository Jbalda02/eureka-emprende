package com.example.eureka.metricas.application.service;

import com.example.eureka.entrepreneurship.domain.model.EmprendimientoMetricas;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.metricas.domain.MetricasBasicas;
import com.example.eureka.metricas.infrastructure.dto.MetricaEmprendimientoDTO;
import com.example.eureka.metricas.port.out.IEmprendimientoMetricasRepository;
import com.example.eureka.metricas.port.out.IMetricasBasicasRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * /v1/metricas/filtros respondía 500: devolvía la entidad y Jackson intentaba serializar los proxies
 * perezosos de Hibernate (ByteBuddyInterceptor). Ahora se devuelve un DTO armado en el servicio.
 */
@ExtendWith(MockitoExtension.class)
class EmprendimientoMetricasServiceImplTest {

    private static final LocalDateTime INICIO = LocalDateTime.of(2020, 1, 1, 0, 0);
    private static final LocalDateTime FIN = LocalDateTime.of(2030, 1, 1, 0, 0);

    @Mock
    private IEmprendimientoMetricasRepository metricasRepository;
    @Mock
    private IEmprendimientosRepository emprendimientosRepository;
    @Mock
    private IMetricasBasicasRepository metricasBasicasRepository;

    private EmprendimientoMetricasServiceImpl servicio;

    @BeforeEach
    void setUp() {
        servicio = new EmprendimientoMetricasServiceImpl(metricasRepository, emprendimientosRepository, metricasBasicasRepository);
    }

    @Test
    void devuelveDtosSerializablesSinElEmprendimientoCompleto() throws Exception {
        Emprendimientos emprendimiento = new Emprendimientos();
        emprendimiento.setId(3);
        MetricasBasicas metrica = new MetricasBasicas();
        metrica.setId(2);
        metrica.setMetrica("Ventas mensuales");
        EmprendimientoMetricas valor = new EmprendimientoMetricas(10L, "1500", emprendimiento, metrica);
        when(emprendimientosRepository.findByFechaCreacionIsBetweenAndId(INICIO, FIN, 3)).thenReturn(emprendimiento);
        when(metricasRepository.findByEmprendimiento(emprendimiento)).thenReturn(List.of(valor));

        List<MetricaEmprendimientoDTO> resultado = servicio.getEmprendimientosFiltros(INICIO, FIN, 3);

        assertThat(resultado).containsExactly(new MetricaEmprendimientoDTO(10L, 3, 2, "Ventas mensuales", "1500"));
        String json = new ObjectMapper().registerModule(new JavaTimeModule()).writeValueAsString(resultado);
        assertThat(json).contains("\"metrica\":\"Ventas mensuales\"").doesNotContain("usuarios");
    }

    @Test
    void siElEmprendimientoNoSeCreoEnElRangoDevuelveListaVacia() {
        when(emprendimientosRepository.findByFechaCreacionIsBetweenAndId(INICIO, FIN, 3)).thenReturn(null);

        assertThat(servicio.getEmprendimientosFiltros(INICIO, FIN, 3)).isEmpty();
        verify(metricasRepository, never()).findByEmprendimiento(any());
    }
}
