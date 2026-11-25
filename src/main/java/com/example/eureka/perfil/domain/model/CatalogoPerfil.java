package com.example.eureka.perfil.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * Campos comunes de los catálogos del perfil de emprendedor (sector, etapa y objetivo, RF-02).
 * Las tres tablas tienen la misma forma (V3__crear_catalogos_perfil_emprendedor.sql).
 */
@Getter
@Setter
@MappedSuperclass
public abstract class CatalogoPerfil {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Column(name = "descripcion", length = 255)
    private String descripcion;

    @Column(name = "orden", nullable = false)
    private Integer orden;

    @Column(name = "activo", nullable = false)
    private Boolean activo;

    /** La pone la base (DEFAULT now()) */
    @Column(name = "fecha_creacion", insertable = false, updatable = false)
    private Instant fechaCreacion;
}
