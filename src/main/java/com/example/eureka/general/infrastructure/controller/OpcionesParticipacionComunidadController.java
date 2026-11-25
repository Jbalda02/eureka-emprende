package com.example.eureka.general.infrastructure.controller;

import org.springframework.security.access.prepost.PreAuthorize;

import com.example.eureka.general.infrastructure.dto.OpcionesParticipacionComunidadDTO;
import com.example.eureka.general.port.in.OpcionesParticipacionComunidadService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/v1/opciones-participacion-comunidad")
@RequiredArgsConstructor
public class OpcionesParticipacionComunidadController {

    private final OpcionesParticipacionComunidadService service;

    @GetMapping
    public List<OpcionesParticipacionComunidadDTO> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public OpcionesParticipacionComunidadDTO obtenerPorId(@PathVariable Integer id) {
        return service.obtenerPorId(id);
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PostMapping("/crear")
    public OpcionesParticipacionComunidadDTO guardar(@RequestBody OpcionesParticipacionComunidadDTO dto) {
        return service.guardar(dto);
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PutMapping("/actualizar/{id}")
    public OpcionesParticipacionComunidadDTO actualizar(@PathVariable Integer id, @RequestBody OpcionesParticipacionComunidadDTO dto) {
        return service.actualizar(id, dto);
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @DeleteMapping("/eliminar/{id}")
    public void eliminar(@PathVariable Integer id) {
        service.eliminar(id);
    }
}
