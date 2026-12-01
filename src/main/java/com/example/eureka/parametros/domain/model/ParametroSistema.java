package com.example.eureka.parametros.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * Parámetro del sistema configurable por el ADMINISTRADOR (RF-11b). Tabla creada por
 * {@code V8__crear_parametros_sistema.sql}; el valor se guarda como texto y lo interpreta cada parámetro.
 */
@Entity
@Table(name = "parametros_sistema")
@Getter
@Setter
@NoArgsConstructor
public class ParametroSistema {

    @Id
    @Column(name = "clave", length = 60)
    private String clave;

    @Column(name = "valor", nullable = false, length = 100)
    private String valor;

    @Column(name = "descripcion", length = 300)
    private String descripcion;

    @Column(name = "fecha_actualizacion", nullable = false)
    private OffsetDateTime fechaActualizacion;

    @Column(name = "id_usuario_actualizacion")
    private Integer idUsuarioActualizacion;
}
