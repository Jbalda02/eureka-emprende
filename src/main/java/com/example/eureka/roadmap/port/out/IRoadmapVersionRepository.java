package com.example.eureka.roadmap.port.out;

import com.example.eureka.roadmap.domain.model.RoadmapVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface IRoadmapVersionRepository extends JpaRepository<RoadmapVersion, Long> {

    Optional<RoadmapVersion> findFirstByIdEmprendimientoAndVigenteTrue(Integer idEmprendimiento);

    @Query("select coalesce(max(v.numeroVersion), 0) from RoadmapVersion v where v.idEmprendimiento = :id")
    int ultimoNumeroVersion(@Param("id") Integer idEmprendimiento);
}
