package com.example.eureka.consentimiento.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Una decisión de consentimiento para IA (RF-38, RNF-16): usuario, versión, alcance, resultado y fecha
 * y hora. Inmutable: no tiene setters y la aplicación solo inserta filas (V5__crear_consentimientos_ia.sql).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "consentimientos_ia")
public class ConsentimientoIa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "id_usuario", nullable = false, updatable = false)
    private Integer idUsuario;

    @Column(name = "version", nullable = false, updatable = false, length = 20)
    private String version;

    @Column(name = "alcance", nullable = false, updatable = false, length = 200)
    private String alcance;

    @Enumerated(EnumType.STRING)
    @Column(name = "resultado", nullable = false, updatable = false, length = 20)
    private ResultadoConsentimiento resultado;

    @Column(name = "fecha_decision", nullable = false, updatable = false)
    private Instant fechaDecision;

    public static ConsentimientoIa registrar(Integer idUsuario, String version, String alcance,
                                             ResultadoConsentimiento resultado, Instant fechaDecision) {
        ConsentimientoIa registro = new ConsentimientoIa();
        registro.idUsuario = idUsuario;
        registro.version = version;
        registro.alcance = alcance;
        registro.resultado = resultado;
        registro.fechaDecision = fechaDecision;
        return registro;
    }

    public List<AlcanceConsentimiento> alcances() {
        return AlcanceConsentimiento.leer(alcance);
    }

    /**
     * RNF-16: el registro debe tener usuario, versión, fecha y hora, alcance y resultado; si falta
     * cualquiera, no autoriza ninguna transferencia
     */
    public boolean estaCompleto() {
        return idUsuario != null && version != null && !version.isBlank() && fechaDecision != null
                && resultado != null && !alcances().isEmpty();
    }
}
