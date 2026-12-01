package com.example.eureka.roadmap.port.out;

import com.example.eureka.roadmap.domain.model.RoadmapTarea;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IRoadmapTareaRepository extends JpaRepository<RoadmapTarea, Long> {
}
