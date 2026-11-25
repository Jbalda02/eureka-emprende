package com.example.eureka.perfil.domain.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

/** Objetivo principal a corto plazo del emprendedor (RF-02) */
@Entity
@NoArgsConstructor
@Table(name = "objetivos_emprendimiento")
public class ObjetivoEmprendimiento extends CatalogoPerfil {
}
