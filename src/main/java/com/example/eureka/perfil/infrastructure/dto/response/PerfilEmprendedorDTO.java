package com.example.eureka.perfil.infrastructure.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/** Atributos de emprendedor del perfil (RF-02). Sus campos son null si no se registraron */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PerfilEmprendedorDTO {

    private ValorCatalogo sector;
    private ValorCatalogo etapa;
    private ValorCatalogo objetivo;
    private LocalDate fechaInicioActividades;
    /** Calculado a partir de fechaInicioActividades; solo lectura */
    private Long antiguedadMeses;
    private Integer tamanoEquipo;
    private Ubicacion ubicacion;

    /** Valor elegido de un catálogo */
    public record ValorCatalogo(Integer id, String nombre) {
    }

    /** Ciudad de operación y su provincia */
    public record Ubicacion(Integer ciudadId, String ciudad, Integer provinciaId, String provincia) {
    }
}
