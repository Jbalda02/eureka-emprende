package com.example.eureka.solicitudes.infrastructure.controller;

import com.example.eureka.solicitudes.infrastructure.dto.SolicitudEmprendimientoDTO;
import com.example.eureka.solicitudes.port.in.SolicitudEmprendimientoService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * CRUD heredado sin uso en el frontend (su tabla solicitudes_emprendimiento no existe en la base: la v2
 * usa solicitudes_aprobacion). Recibía usuarioId y usuarioAdministradorId del cliente y permitía a
 * cualquier sesión crear, editar o borrar solicitudes ajenas: queda solo para ADMINISTRADOR (RNF-03)
 */
@RestController
@RequestMapping("/solicitudes-emprendimiento")
@PreAuthorize("hasRole('ADMINISTRADOR')")
@RequiredArgsConstructor
public class SolicitudEmprendimientoController {

    private final SolicitudEmprendimientoService service;

    @PostMapping
    public SolicitudEmprendimientoDTO crear(@RequestBody SolicitudEmprendimientoDTO dto) {
        return service.crear(dto);
    }

    @GetMapping("/{id}")
    public SolicitudEmprendimientoDTO obtenerPorId(@PathVariable Integer id) {
        return service.obtenerPorId(id);
    }

    @GetMapping
    public List<SolicitudEmprendimientoDTO> obtenerTodos() {
        return service.obtenerTodos();
    }

    @PutMapping("/{id}")
    public SolicitudEmprendimientoDTO actualizar(@PathVariable Integer id, @RequestBody SolicitudEmprendimientoDTO dto) {
        return service.actualizar(id, dto);
    }

    @DeleteMapping("/{id}")
    public void eliminar(@PathVariable Integer id) {
        service.eliminar(id);
    }
}

