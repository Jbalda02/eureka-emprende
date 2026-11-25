package com.example.eureka.perfil.infrastructure.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Respuesta de GET /v1/catalogos/perfil-emprendedor: los tres catálogos activos para el formulario */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CatalogosPerfilDTO {

    private List<ElementoCatalogoDTO> sectores;
    private List<ElementoCatalogoDTO> etapas;
    private List<ElementoCatalogoDTO> objetivos;
}
