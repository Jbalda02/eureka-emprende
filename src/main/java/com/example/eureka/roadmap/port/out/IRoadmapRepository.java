package com.example.eureka.roadmap.port.out;

import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.roadmap.domain.model.Roadmap;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Tabla heredada "roadmaps" de la v1: solo lectura desde el Sprint 5 (no se crean filas nuevas) */
public interface IRoadmapRepository extends JpaRepository<Roadmap, Integer> {

    /** La tabla no impide varias filas por emprendimiento: se usa la más reciente */
    List<Roadmap> findByEmprendimientoOrderByFechaCreacionDescIdDesc(Emprendimientos emprendimiento);

}
