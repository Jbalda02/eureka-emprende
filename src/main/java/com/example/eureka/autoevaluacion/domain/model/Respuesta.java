package com.example.eureka.autoevaluacion.domain.model;


import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.formulario.domain.model.Formulario;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;

@Data
@Entity
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"formulario","emprendimientos", "respuesta"})  // Excluir relación del toString
@Table(name = "respuesta")
public class Respuesta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_respuesta")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_formulario", nullable = false)
    private Formulario formulario;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_emprendimiento", nullable = false)
    private Emprendimientos emprendimientos;

    @Column(name = "fecha_respuesta", nullable = false)
    private LocalDateTime fechaRespuesta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_valoracion_origen", nullable = false)
    private Respuesta respuesta;

    @Column(name = "es_autoevaluacion")
    private Boolean esAutoEvaluacion;

    /** RF-07 (T4.4): canal de la valoración, QR o ENLACE; null en las anteriores y en las autoevaluaciones */
    @Column(name = "canal_origen", length = 20)
    private String canalOrigen;

    public static final String CANAL_QR = "QR";
    public static final String CANAL_ENLACE = "ENLACE";





}
