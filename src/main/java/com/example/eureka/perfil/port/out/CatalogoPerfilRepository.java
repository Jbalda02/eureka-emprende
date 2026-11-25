package com.example.eureka.perfil.port.out;

import com.example.eureka.perfil.domain.model.CatalogoPerfil;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;

import java.util.List;

/**
 * Consultas comunes a los tres catálogos del perfil de emprendedor
 */
@NoRepositoryBean
public interface CatalogoPerfilRepository<T extends CatalogoPerfil> extends JpaRepository<T, Integer> {

    List<T> findAllByOrderByOrdenAscNombreAsc();

    List<T> findAllByActivoTrueOrderByOrdenAscNombreAsc();

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Integer id);
}
