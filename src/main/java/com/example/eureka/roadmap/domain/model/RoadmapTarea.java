package com.example.eureka.roadmap.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Tarea de una fase: HITO (la cierra el sistema, RF-13) o MANUAL */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "roadmap_tareas")
public class RoadmapTarea {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_fase", nullable = false)
    private RoadmapFase fase;

    @Column(name = "orden", nullable = false)
    private Integer orden;

    @Column(name = "titulo", nullable = false, length = 200)
    private String titulo;

    @Column(name = "descripcion", length = 1000)
    private String descripcion;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_verificacion", nullable = false, length = 10)
    private TipoVerificacion tipoVerificacion;

    @Enumerated(EnumType.STRING)
    @Column(name = "hito", length = 40)
    private HitoRoadmap hito;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoTarea estado = EstadoTarea.PENDIENTE;

    @Enumerated(EnumType.STRING)
    @Column(name = "completada_por", length = 20)
    private CompletadaPor completadaPor;

    @Column(name = "fecha_completada")
    private Instant fechaCompletada;

    @Enumerated(EnumType.STRING)
    @Column(name = "retroalimentacion", length = 20)
    private Retroalimentacion retroalimentacion;

    @Column(name = "fecha_retroalimentacion")
    private Instant fechaRetroalimentacion;

    public boolean completada() {
        return estado == EstadoTarea.COMPLETADA;
    }

    public void completar(CompletadaPor quien, Instant cuando) {
        estado = EstadoTarea.COMPLETADA;
        completadaPor = quien;
        fechaCompletada = cuando;
    }

    public void reabrir() {
        estado = EstadoTarea.PENDIENTE;
        completadaPor = null;
        fechaCompletada = null;
    }
}
