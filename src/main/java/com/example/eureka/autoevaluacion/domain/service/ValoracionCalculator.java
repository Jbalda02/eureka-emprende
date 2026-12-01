package com.example.eureka.autoevaluacion.domain.service;

import com.example.eureka.entrepreneurship.domain.model.OpcionRespuesta;
import com.example.eureka.formulario.port.out.IOpcionRespuestaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ValoracionCalculator {

    private final IOpcionRespuestaRepository opcionRespuestaRepository;

    public Double calcularPromedioValoracion(Integer idRespuestaValoracion) {
        // Mismo cálculo que el disparo de la autoevaluación: solo preguntas de estrellas (RF-10).
        // Sin respuestas de estrellas devuelve 0.0, como antes
        List<OpcionRespuesta> opciones = opcionRespuestaRepository.findByRespuestaId(idRespuestaValoracion);
        return PromedioValoracion.calcular(opciones)
                .map(p -> p.setScale(2, java.math.RoundingMode.HALF_UP).doubleValue())
                .orElse(0.0);
    }
}
