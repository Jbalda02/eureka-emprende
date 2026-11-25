package com.example.eureka.perfil.infrastructure.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Cuerpo de POST y PUT /v1/catalogos/{tipo} (solo ADMINISTRADOR) */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CatalogoRequestDTO {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    private String nombre;

    @Size(max = 255, message = "La descripción no puede superar los 255 caracteres")
    private String descripcion;

    @Min(value = 0, message = "El orden debe ser como mínimo 0")
    @Max(value = 9999, message = "El orden debe ser como máximo 9999")
    private Integer orden;

    private Boolean activo;
}
