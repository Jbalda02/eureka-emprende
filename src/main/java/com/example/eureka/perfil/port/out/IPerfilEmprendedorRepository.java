package com.example.eureka.perfil.port.out;

import com.example.eureka.perfil.domain.model.PerfilEmprendedor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IPerfilEmprendedorRepository extends JpaRepository<PerfilEmprendedor, Long> {

    Optional<PerfilEmprendedor> findByUsuario_Id(Integer idUsuario);

    long countBySector_Id(Integer idSector);

    long countByEtapa_Id(Integer idEtapa);

    long countByObjetivo_Id(Integer idObjetivo);
}
