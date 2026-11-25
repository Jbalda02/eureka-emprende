package com.example.eureka.entrepreneurship.port.out;

import com.example.eureka.entrepreneurship.domain.model.EmprendimientoQr;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface IEmprendimientoQrRepository extends JpaRepository<EmprendimientoQr, Long> {
    Optional<EmprendimientoQr> findByEmprendimientoId(Integer emprendimientoId);

    Optional<EmprendimientoQr> findByTokenPublico(String tokenPublico);
}
