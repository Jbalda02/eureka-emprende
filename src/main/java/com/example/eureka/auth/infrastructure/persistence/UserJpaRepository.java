package com.example.eureka.auth.infrastructure.persistence;

import com.example.eureka.auth.domain.Usuarios;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

interface UserJpaRepository extends JpaRepository<Usuarios, Integer> {

    /**
     * Sin distinguir mayúsculas ni espacios en los extremos, en la base y en el valor buscado.
     * Devuelve lista porque nada en el esquema impide dos correos que solo difieran en mayúsculas
     */
    @Query("SELECT u FROM Usuarios u WHERE LOWER(TRIM(u.correo)) = LOWER(TRIM(:correo))")
    List<Usuarios> buscarPorCorreoNormalizado(@Param("correo") String correo);

    List<Usuarios> findAllByRol_Nombre(String rolNombre);
}