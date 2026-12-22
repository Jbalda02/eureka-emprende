package com.example.eureka.ia.infrastructure.controller;

import com.example.eureka.ia.infrastructure.dto.response.ReporteConsumoIaDTO;
import com.example.eureka.ia.port.in.ReporteConsumoIaService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Consumo de IA (tokens) y costo estimado, solo ADMINISTRADOR (RF-33, RNF-03). El rol también se exige en
 * la cadena de seguridad. Contrato: docs/api/consumo-ia.md.
 */
@RestController
@RequestMapping("/v1/admin/consumo-ia")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class ConsumoIaAdminController {

    private final ReporteConsumoIaService reporteConsumoIaService;

    /** {@code GET /v1/admin/consumo-ia?desde=2026-12-01&hasta=2026-12-15}; sin fechas, los últimos 30 días */
    @GetMapping
    public ReporteConsumoIaDTO reporte(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return reporteConsumoIaService.reporte(desde, hasta);
    }
}
