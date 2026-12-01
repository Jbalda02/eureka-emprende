package com.example.eureka.roadmap.domain.model;

import com.example.eureka.ia.domain.model.OrigenRespuestaIa;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Una versión del roadmap de un emprendimiento (V9__crear_roadmap_estructurado.sql). Cada generación o
 * regeneración crea una; a lo sumo una es vigente por emprendimiento (índice único parcial).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "roadmap_versiones")
public class RoadmapVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "id_emprendimiento", nullable = false)
    private Integer idEmprendimiento;

    @Column(name = "numero_version", nullable = false)
    private Integer numeroVersion;

    @Column(name = "vigente", nullable = false)
    private boolean vigente = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "origen", nullable = false, length = 20)
    private OrigenRespuestaIa origen;

    @Column(name = "degradado", nullable = false)
    private boolean degradado;

    @Column(name = "motivo_degradacion", length = 40)
    private String motivoDegradacion;

    @Column(name = "proveedor", nullable = false, length = 30)
    private String proveedor;

    @Column(name = "modelo", length = 100)
    private String modelo;

    /** Fuentes de datos usadas (RNF-05) */
    @Column(name = "fuentes", length = 300)
    private String fuentes;

    @Column(name = "id_usuario_solicitante")
    private Integer idUsuarioSolicitante;

    @Column(name = "fecha_generacion", nullable = false)
    private Instant fechaGeneracion;

    @OneToMany(mappedBy = "version", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden ASC")
    private List<RoadmapFase> fases = new ArrayList<>();

    public void agregarFase(RoadmapFase fase) {
        fase.setVersion(this);
        fases.add(fase);
    }

    /** Todas las tareas en orden de fase y de tarea */
    public List<RoadmapTarea> tareas() {
        return fases.stream().flatMap(f -> f.getTareas().stream()).toList();
    }
}
