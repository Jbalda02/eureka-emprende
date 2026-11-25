package com.example.eureka.auth.port.out;

import com.example.eureka.auth.domain.TokenRestablecimientoContrasena;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface ITokenRestablecimientoRepository extends JpaRepository<TokenRestablecimientoContrasena, Long> {

    Optional<TokenRestablecimientoContrasena> findByTokenHash(String tokenHash);

    /**
     * Invalidar los tokens pendientes (no usados) del usuario antes de emitir uno nuevo.
     * Los ya usados se conservan como registro de auditoría.
     */
    @Modifying
    @Query("DELETE FROM TokenRestablecimientoContrasena t WHERE t.usuario.id = :idUsuario AND t.fechaUso IS NULL")
    int eliminarPendientesDelUsuario(@Param("idUsuario") Integer idUsuario);

    /**
     * Marcar el token como usado solo si sigue pendiente. Devuelve 0 si otra petición lo usó
     * primero, lo que garantiza el uso único aun con solicitudes simultáneas (RNF-08).
     */
    @Modifying
    @Query("UPDATE TokenRestablecimientoContrasena t SET t.fechaUso = :fechaUso WHERE t.id = :id AND t.fechaUso IS NULL")
    int marcarComoUsado(@Param("id") Long id, @Param("fechaUso") Instant fechaUso);

    /**
     * Momento del último restablecimiento de contraseña del usuario (null si nunca restableció).
     * Los JWT emitidos antes quedan invalidados. Usa el índice idx_tokens_restablecimiento_usuario
     */
    @Query("SELECT MAX(t.fechaUso) FROM TokenRestablecimientoContrasena t WHERE t.usuario.id = :idUsuario")
    Instant ultimoRestablecimiento(@Param("idUsuario") Integer idUsuario);
}
