package com.example.eureka.metricas.infrastructure.controller;

import com.example.eureka.entrepreneurship.domain.model.EmprendimientoMetricas;
import com.example.eureka.entrepreneurship.port.in.EmprendimientoService;
import com.example.eureka.metricas.infrastructure.dto.EmprendimientoMetricaDTO;
import com.example.eureka.metricas.port.in.EmprendimientoMetricasService;
import com.example.eureka.metricas.port.in.MetricasBasicasService;
import com.example.eureka.entrepreneurship.aplication.service.AccesoEmprendimientos;
import com.example.eureka.metricas.infrastructure.dto.MetricaEmprendimientoDTO;
import com.example.eureka.shared.exception.DatosInvalidosException;
import com.example.eureka.shared.util.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/v1/metricas")
@RequiredArgsConstructor
public class MetricasController {

    private final MetricasBasicasService metricasBasicasService;
    private final EmprendimientoMetricasService emprendimientoMetricasService;
    private final EmprendimientoService emprendimientoService;
    private final AccesoEmprendimientos accesoEmprendimientos;

    /** Métricas de todos los emprendimientos: solo ADMINISTRADOR (RNF-03) */
    @GetMapping("/cantidad-visualizacion")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<Page<MetricaEmprendimientoDTO>> obtenerMetricasCantidad(@org.springdoc.core.annotations.ParameterObject Pageable pageable){
        return ResponseEntity.ok(emprendimientoMetricasService.getEmprendimientosVisualizacion(pageable));
    }

    /**
     * Métricas de un emprendimiento: su dueño o un ADMINISTRADOR (RNF-03). Fechas ISO 8601 con hora
     * (2026-01-01T00:00:00). Antes respondía 500 al serializar la entidad con relaciones perezosas
     */
    @GetMapping("/filtros/{fechaInicio}/{fechaFin}/{idEmprendimiento}")
    public ResponseEntity<List<MetricaEmprendimientoDTO>> obtenerMetricasFiltros(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaInicio,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaFin,
            @PathVariable Integer idEmprendimiento,
            @AuthenticationPrincipal CustomUserDetails usuario){
        accesoEmprendimientos.exigirDuenoOAdmin(idEmprendimiento, usuario);
        if (fechaInicio.isAfter(fechaFin)) {
            throw new DatosInvalidosException("fechaInicio", "La fecha de inicio no puede ser posterior a la fecha de fin");
        }
        return ResponseEntity.ok(emprendimientoMetricasService.getEmprendimientosFiltros(fechaInicio, fechaFin, idEmprendimiento));
    }

    /** Escribir métricas de cualquier emprendimiento: solo ADMINISTRADOR (antes, cualquier sesión) */
    @PutMapping("/update")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<MetricaEmprendimientoDTO> actualizarMetricas(@RequestBody EmprendimientoMetricas emprendimientoMetricas){
        return ResponseEntity.ok(MetricaEmprendimientoDTO.de(emprendimientoMetricasService.update(emprendimientoMetricas)));
    }

    @PostMapping("/save")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<MetricaEmprendimientoDTO> guardarMetricas(@RequestBody EmprendimientoMetricaDTO emprendimientoMetricas){
        return ResponseEntity.ok(MetricaEmprendimientoDTO.de(emprendimientoMetricasService.save(emprendimientoMetricas)));

    }



}
