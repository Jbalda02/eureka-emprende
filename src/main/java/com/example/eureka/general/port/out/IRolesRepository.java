package com.example.eureka.general.port.out;

import com.example.eureka.auth.domain.Roles;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IRolesRepository extends JpaRepository<Roles, Integer> {

    /** Por nombre ("ADMINISTRADOR", "EMPRENDEDOR"): no depende de los ids de cada base */
    Optional<Roles> findByNombre(String nombre);
}
