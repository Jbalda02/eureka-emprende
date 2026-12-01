package com.example.eureka.asistente.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Conversación del asistente de un usuario (V10__crear_asistente_y_consumo_ia.sql; RF-18, RF-20) */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "asistente_conversaciones")
public class Conversacion {

    public static final int LARGO_TITULO = 80;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "id_usuario", nullable = false)
    private Integer idUsuario;

    /** Emprendimiento en foco, o null para todos los del usuario */
    @Column(name = "id_emprendimiento")
    private Integer idEmprendimiento;

    @Column(name = "titulo", nullable = false, length = LARGO_TITULO)
    private String titulo;

    @Column(name = "fecha_creacion", nullable = false)
    private Instant fechaCreacion;

    @Column(name = "fecha_actualizacion", nullable = false)
    private Instant fechaActualizacion;

    /** Título a partir del primer mensaje */
    public static String tituloDe(String mensaje) {
        String limpio = mensaje == null ? "" : mensaje.strip().replaceAll("\\s+", " ");
        if (limpio.isEmpty()) {
            return "Conversación";
        }
        return limpio.length() <= LARGO_TITULO ? limpio : limpio.substring(0, LARGO_TITULO - 3) + "...";
    }
}
