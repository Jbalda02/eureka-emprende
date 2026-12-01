package com.example.eureka.ia.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Un uso de IA (V10__crear_asistente_y_consumo_ia.sql): quién, sobre qué emprendimiento, cuándo, con qué
 * proveedor y modelo, resultado, tokens, latencia y fuentes de datos (RF-33, RNF-05). También es la base
 * del límite de mensajes del asistente (RF-21). Nunca guarda el prompt ni la respuesta.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "consumos_ia")
public class ConsumoIa {

    public static final String RESULTADO_EXITO = "exito";
    public static final String RESULTADO_DEGRADADO = "degradado";
    public static final String RESULTADO_PLANTILLA = "plantilla";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "id_usuario")
    private Integer idUsuario;

    @Column(name = "id_emprendimiento")
    private Integer idEmprendimiento;

    @Enumerated(EnumType.STRING)
    @Column(name = "modulo", nullable = false, length = 20)
    private ModuloIa modulo;

    @Column(name = "operacion", nullable = false, length = 40)
    private String operacion;

    @Column(name = "proveedor", nullable = false, length = 30)
    private String proveedor;

    @Column(name = "modelo", length = 100)
    private String modelo;

    /** exito, degradado o plantilla */
    @Column(name = "resultado", nullable = false, length = 30)
    private String resultado;

    @Column(name = "motivo_degradacion", length = 40)
    private String motivoDegradacion;

    @Column(name = "tokens_entrada")
    private Integer tokensEntrada;

    @Column(name = "tokens_salida")
    private Integer tokensSalida;

    @Column(name = "latencia_ms")
    private Integer latenciaMs;

    @Column(name = "fuentes", length = 300)
    private String fuentes;

    @Column(name = "fecha", nullable = false)
    private Instant fecha;
}
