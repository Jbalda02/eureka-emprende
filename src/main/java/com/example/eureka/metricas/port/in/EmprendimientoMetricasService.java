package com.example.eureka.metricas.port.in;

import com.example.eureka.entrepreneurship.domain.model.EmprendimientoMetricas;
import com.example.eureka.metricas.infrastructure.dto.EmprendimientoMetricaDTO;
import com.example.eureka.metricas.infrastructure.dto.MetricaEmprendimientoDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface EmprendimientoMetricasService {

    EmprendimientoMetricas save (EmprendimientoMetricaDTO emprendimientoMetricaDTO);
    EmprendimientoMetricas update(EmprendimientoMetricas emprendimientoMetricas);
    EmprendimientoMetricas findById(Long id);
    List<EmprendimientoMetricas> findAll();
    void delete(Long id);
    Page<MetricaEmprendimientoDTO> getEmprendimientosVisualizacion(Pageable pageable);
    /** Métricas del emprendimiento si se creó entre las fechas; lista vacía si no */
    List<MetricaEmprendimientoDTO> getEmprendimientosFiltros(LocalDateTime fechaInicio, LocalDateTime fechaFin, Integer idEmprendimientos);

}
