package com.example.eureka.consentimiento.port.out;

import com.example.eureka.consentimiento.domain.model.ConsentimientoIa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IConsentimientoIaRepository extends JpaRepository<ConsentimientoIa, Long> {

    /** La decisión más reciente del usuario: define si el consentimiento está vigente */
    Optional<ConsentimientoIa> findFirstByIdUsuarioOrderByFechaDecisionDescIdDesc(Integer idUsuario);

    List<ConsentimientoIa> findByIdUsuarioOrderByFechaDecisionDescIdDesc(Integer idUsuario);
}
