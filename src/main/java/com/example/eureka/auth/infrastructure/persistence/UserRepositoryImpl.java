package com.example.eureka.auth.infrastructure.persistence;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.auth.port.out.IUserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Slf4j
@Component
public class UserRepositoryImpl implements IUserRepository {

    private final UserJpaRepository jpaRepository;

    public UserRepositoryImpl(UserJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Usuarios obtenerUsuarioCorreo(String correo) {
        return porCorreo(correo);
    }

    @Override
    public Integer obtenerIdPorCorreo(String correo) {
        Usuarios usuario = porCorreo(correo);
        return usuario == null ? null : usuario.getId();
    }

    @Override
    public Usuarios findByCorreo(String correo) {
        return porCorreo(correo);
    }

    /**
     * Búsqueda del login, la recuperación de contraseña y el registro: " Ana@UEES.edu.ec " encuentra a
     * "ana@uees.edu.ec". Si hubiera dos cuentas que solo difieren en mayúsculas, gana la coincidencia
     * exacta; sin ella no se elige ninguna (sería adivinar a qué cuenta entrar)
     */
    private Usuarios porCorreo(String correo) {
        if (correo == null || correo.isBlank()) {
            return null;
        }
        List<Usuarios> encontrados = jpaRepository.buscarPorCorreoNormalizado(correo.trim());
        if (encontrados.size() <= 1) {
            return encontrados.isEmpty() ? null : encontrados.get(0);
        }
        String buscado = correo.trim();
        Usuarios exacto = encontrados.stream()
                .filter(u -> u.getCorreo() != null && u.getCorreo().trim().equals(buscado))
                .findFirst()
                .orElse(null);
        log.warn("modulo=auth operacion=buscar_por_correo resultado=correo_ambiguo coincidencias={} exacta={}",
                encontrados.size(), exacto != null);
        return exacto;
    }

    @Override
    public List<Usuarios> findAllByRol_Nombre(String rolNombre) {
        return jpaRepository.findAllByRol_Nombre(rolNombre);
    }

    @Override
    public Usuarios save(Usuarios usuario) {
        return jpaRepository.save(usuario);
    }

    @Override
    public Optional<Usuarios> findById(Integer id) {
        return jpaRepository.findById(id);
    }

    @Override
    public List<Usuarios> findAll() {
        return jpaRepository.findAll();
    }

    @Override
    public void deleteById(Integer id) {
        jpaRepository.deleteById(id);
    }

    @Override
    public boolean existsById(Integer id) {
        return jpaRepository.existsById(id);
    }
}