package com.example.eureka.entrepreneurship.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

@Entity
@Table(name = "emprendimiento_qr")
@Getter
@Setter
public class EmprendimientoQr {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "emprendimiento_id", nullable = false, unique = true)
    private Emprendimientos emprendimiento;

    @Column(name = "token_publico", nullable = false, unique = true, length = 36)
    private String tokenPublico;

    @Column(name = "estado_qr", nullable = false, length = 20)
    private String estadoQr = "ACTIVO";

    @Column(name = "fecha_creacion", nullable = false)
    private OffsetDateTime fechaCreacion = OffsetDateTime.now();

    @Column(name = "fecha_revocacion")
    private OffsetDateTime fechaRevocacion;
}
