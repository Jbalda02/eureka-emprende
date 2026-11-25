package com.example.eureka.perfil.domain.model;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.general.domain.model.Ciudades;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Atributos propios del emprendedor que alimentan la personalización de la IA (RF-02). Uno por
 * usuario (V4__crear_perfiles_emprendedor.sql). Todos los atributos son opcionales: el perfil puede
 * estar incompleto (RF-04 calcula su completitud).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "perfiles_emprendedor")
public class PerfilEmprendedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false, unique = true)
    private Usuarios usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_sector")
    private SectorEmprendimiento sector;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_etapa")
    private EtapaEmprendimiento etapa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_objetivo")
    private ObjetivoEmprendimiento objetivo;

    /** La antigüedad se calcula a partir de esta fecha */
    @Column(name = "fecha_inicio_actividades")
    private LocalDate fechaInicioActividades;

    @Column(name = "tamano_equipo")
    private Integer tamanoEquipo;

    /** Ubicación operativa: catálogo existente de ciudades */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_ciudad")
    private Ciudades ciudad;

    @Column(name = "fecha_actualizacion", nullable = false)
    private Instant fechaActualizacion;
}
