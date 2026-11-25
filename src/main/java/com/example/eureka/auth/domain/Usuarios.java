package com.example.eureka.auth.domain;

import com.example.eureka.shared.enums.Genero;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;

@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
@Data
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "usuarios")
public class Usuarios {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @Column(name = "id_usuario", nullable = false)
    private Integer id;

    @Column(name = "nombre", nullable = false)
    private String nombre;

    @Column(name = "apellido", nullable = false)
    private String apellido;

    @Enumerated(EnumType.STRING)
    @Column(name = "genero", nullable = false)
    private Genero genero;

    @Column(name = "correo", nullable = false)
    private String correo;

    @JsonIgnore
    @Column(name = "contrasena", nullable = false)
    private String contrasena;

    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime fechaRegistro;

    @Column(name = "fecha_nacimiento", nullable = true)
    private LocalDateTime fechaNacimiento;

    @Column(name = "activo", nullable = false)
    private Boolean activo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rol", nullable = false)
    private Roles rol;

    /**
     * Claves en el almacenamiento de la foto de perfil y su miniatura (RF-01, V2). Nunca se serializan:
     * el cliente recibe URLs firmadas de vigencia limitada (RNF-17, RNF-18)
     */
    @JsonIgnore
    @Column(name = "foto_perfil")
    private String fotoPerfil;

    @JsonIgnore
    @Column(name = "foto_miniatura")
    private String fotoMiniatura;

    @JsonIgnore
    @Column(name = "fecha_actualizacion_foto")
    private Instant fechaActualizacionFoto;
}
