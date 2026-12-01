package com.example.eureka.parametros.port.out;

import com.example.eureka.parametros.domain.model.ParametroSistema;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface IParametroSistemaRepository extends JpaRepository<ParametroSistema, String> {
}
