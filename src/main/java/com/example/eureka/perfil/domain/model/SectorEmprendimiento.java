package com.example.eureka.perfil.domain.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

/** Sector o industria del emprendedor (RF-02) */
@Entity
@NoArgsConstructor
@Table(name = "sectores_emprendimiento")
public class SectorEmprendimiento extends CatalogoPerfil {
}
