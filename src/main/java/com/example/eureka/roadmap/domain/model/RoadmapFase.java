package com.example.eureka.roadmap.domain.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "roadmap_fases")
public class RoadmapFase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_version", nullable = false)
    private RoadmapVersion version;

    @Column(name = "orden", nullable = false)
    private Integer orden;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Column(name = "objetivo", length = 500)
    private String objetivo;

    @OneToMany(mappedBy = "fase", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden ASC")
    private List<RoadmapTarea> tareas = new ArrayList<>();

    public void agregarTarea(RoadmapTarea tarea) {
        tarea.setFase(this);
        tareas.add(tarea);
    }
}
