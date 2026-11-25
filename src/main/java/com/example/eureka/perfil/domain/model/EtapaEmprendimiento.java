package com.example.eureka.perfil.domain.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

/** Etapa del emprendimiento (RF-02) */
@Entity
@NoArgsConstructor
@Table(name = "etapas_emprendimiento")
public class EtapaEmprendimiento extends CatalogoPerfil {
}
