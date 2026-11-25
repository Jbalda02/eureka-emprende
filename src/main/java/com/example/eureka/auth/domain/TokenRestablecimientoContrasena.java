package com.example.eureka.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Duration;
import java.time.Instant;

/**
 * Token de un solo uso para restablecer la contraseña (RF-36). Solo se persiste el hash SHA-256
 * del token; el valor en claro únicamente viaja en el enlace enviado por correo (RNF-08).
 * Tabla creada por {@code V1__crear_tokens_restablecimiento_contrasena.sql}.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tokens_restablecimiento_contrasena")
public class TokenRestablecimientoContrasena {

    /** RNF-08: el enlace vence a los 30 minutos (vigente hasta los 30 minutos inclusive) */
    public static final Duration VIGENCIA = Duration.ofMinutes(30);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuarios usuario;

    @Column(name = "token_hash", nullable = false, length = 64, unique = true)
    private String tokenHash;

    @Column(name = "fecha_creacion", nullable = false)
    private Instant fechaCreacion;

    @Column(name = "fecha_expiracion", nullable = false)
    private Instant fechaExpiracion;

    @Column(name = "fecha_uso")
    private Instant fechaUso;

    /**
     * Crear un token pendiente que vence {@link #VIGENCIA} después de su emisión
     */
    public static TokenRestablecimientoContrasena emitir(Usuarios usuario, String tokenHash, Instant ahora) {
        TokenRestablecimientoContrasena token = new TokenRestablecimientoContrasena();
        token.setUsuario(usuario);
        token.setTokenHash(tokenHash);
        token.setFechaCreacion(ahora);
        token.setFechaExpiracion(ahora.plus(VIGENCIA));
        return token;
    }

    /**
     * Estado del token en el instante indicado. Valores límite del Entregable 04, Caso 3:
     * vigente de 0 a 30 minutos inclusive, vencido desde los 30 minutos y un instante,
     * e inválido si la fecha de emisión es posterior al instante actual.
     */
    public Estado evaluar(Instant ahora) {
        if (fechaUso != null) {
            return Estado.USADO;
        }
        if (ahora.isBefore(fechaCreacion)) {
            return Estado.EMISION_FUTURA;
        }
        if (ahora.isAfter(fechaExpiracion)) {
            return Estado.VENCIDO;
        }
        return Estado.VIGENTE;
    }

    public enum Estado {
        VIGENTE,
        USADO,
        VENCIDO,
        /** Fecha de emisión posterior al reloj del servidor (desfase o manipulación) */
        EMISION_FUTURA
    }
}
