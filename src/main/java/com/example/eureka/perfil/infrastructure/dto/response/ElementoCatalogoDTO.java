package com.example.eureka.perfil.infrastructure.dto.response;

import com.example.eureka.perfil.domain.model.CatalogoPerfil;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Elemento de un catálogo del perfil de emprendedor */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ElementoCatalogoDTO {

    private Integer id;
    private String nombre;
    private String descripcion;
    private Integer orden;
    private Boolean activo;

    public static ElementoCatalogoDTO de(CatalogoPerfil elemento) {
        return new ElementoCatalogoDTO(elemento.getId(), elemento.getNombre(), elemento.getDescripcion(),
                elemento.getOrden(), elemento.getActivo());
    }
}
