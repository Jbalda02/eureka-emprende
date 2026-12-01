package com.example.eureka.ia.port.out;

import com.example.eureka.ia.domain.model.ConsumoIa;
import com.example.eureka.ia.domain.model.ModuloIa;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface IConsumoIaRepository extends JpaRepository<ConsumoIa, Long> {

    /** Usos de un módulo por un usuario desde una fecha (límite de RF-21) */
    long countByIdUsuarioAndModuloAndFechaAfter(Integer idUsuario, ModuloIa modulo, Instant desde);

    /** El uso más antiguo dentro de la ventana: cuando sale de ella se libera un mensaje */
    Optional<ConsumoIa> findFirstByIdUsuarioAndModuloAndFechaAfterOrderByFechaAsc(Integer idUsuario, ModuloIa modulo,
                                                                                  Instant desde);
}
