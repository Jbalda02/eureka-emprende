package com.example.eureka.entrepreneurship.port.out;

import com.example.eureka.entrepreneurship.domain.model.EmprendimientoQr;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IEmprendimientoQrRepository extends JpaRepository<EmprendimientoQr, Long> {

    Optional<EmprendimientoQr> findByEmprendimientoId(Integer emprendimientoId);

    Optional<EmprendimientoQr> findByTokenPublico(String tokenPublico);

    /**
     * Crea el QR del emprendimiento solo si todavía no tiene uno. Con ON CONFLICT, dos peticiones
     * simultáneas no fallan por la restricción única: la segunda no inserta nada.
     *
     * @return 1 si lo creó, 0 si ya existía
     */
    @Modifying
    @Query(value = "INSERT INTO public.emprendimiento_qr (emprendimiento_id, token_publico) "
            + "VALUES (:emprendimientoId, :token) ON CONFLICT (emprendimiento_id) DO NOTHING",
            nativeQuery = true)
    int insertarSiNoExiste(@Param("emprendimientoId") Integer emprendimientoId, @Param("token") String token);
}
