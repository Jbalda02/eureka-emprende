package com.example.eureka.general.infrastructure.controller;

import org.springframework.security.access.prepost.PreAuthorize;

import com.example.eureka.general.infrastructure.dto.DeclaracionesFinalesDTO;
import com.example.eureka.general.port.in.DeclaracionesFinalesService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/v1/declaraciones-finales")
@RequiredArgsConstructor
public class DeclaracionesFinalesController {

    private final DeclaracionesFinalesService service;

    @GetMapping
    public List<DeclaracionesFinalesDTO> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public DeclaracionesFinalesDTO obtenerPorId(@PathVariable Integer id) {
        return service.obtenerPorId(id);
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PostMapping("/crear")
    public DeclaracionesFinalesDTO guardar(@RequestBody DeclaracionesFinalesDTO dto) {
        return service.guardar(dto);
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PutMapping("/actualizar/{id}")
    public DeclaracionesFinalesDTO actualizar(@PathVariable Integer id, @RequestBody DeclaracionesFinalesDTO dto) {
        return service.actualizar(id, dto);
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @DeleteMapping("/eliminar/{id}")
    public void eliminar(@PathVariable Integer id) {
        service.eliminar(id);
    }
}
