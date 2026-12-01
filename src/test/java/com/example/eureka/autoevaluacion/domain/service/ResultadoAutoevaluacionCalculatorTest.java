package com.example.eureka.autoevaluacion.domain.service;

import com.example.eureka.autoevaluacion.domain.model.Respuesta;
import com.example.eureka.autoevaluacion.infrastructure.dto.ResultadoAutoevaluacionDTO;
import com.example.eureka.autoevaluacion.infrastructure.dto.ResultadoAutoevaluacionDTO.Dimension;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.domain.model.OpcionRespuesta;
import com.example.eureka.formulario.domain.model.Opciones;
import com.example.eureka.formulario.domain.model.Pregunta;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Resultado de la autoevaluación por dimensión (RF-08, T4.6) */
class ResultadoAutoevaluacionCalculatorTest {

    private static final BigDecimal UMBRAL = new BigDecimal("2.0");

    @Test
    void calculaDimensionesBrechasEtapaYRecomendacion() {
        Respuesta valoracion = new Respuesta();
        valoracion.setId(24);
        valoracion.setCanalOrigen("ENLACE");
        List<OpcionRespuesta> respuestasValoracion = List.of(
                escala(3, 5, 1), escala(1, 5, 1), escala(2, 5, 4), escala(4, 10, 3));
        Opciones causa = new Opciones();
        causa.setIdOpcion(4L);
        causa.setOpcion("Atención al cliente");
        List<OpcionRespuesta> respuestasAutoeval = List.of(multiple(10, causa), multiple(10, null));

        ResultadoAutoevaluacionDTO r = ResultadoAutoevaluacionCalculator.calcular(autoevaluacion(), respuestasAutoeval,
                valoracion, respuestasValoracion, UMBRAL);

        assertThat(r.idAutoevaluacion()).isEqualTo(25);
        assertThat(r.idEmprendimiento()).isEqualTo(5);
        assertThat(r.valoracionOrigen().promedio()).isEqualByComparingTo("2.00");
        assertThat(r.valoracionOrigen().canalOrigen()).isEqualTo("ENLACE");
        assertThat(r.etapa().codigo()).isEqualTo("EN_DESARROLLO");
        assertThat(r.dimensiones()).extracting(Dimension::idPregunta).containsExactly(1, 2, 3);
        assertThat(r.dimensiones().get(1).porcentaje()).isEqualByComparingTo("80.0");
        assertThat(r.brechas()).extracting(Dimension::idPregunta).containsExactlyInAnyOrder(1, 3);
        assertThat(r.brechas()).allMatch(Dimension::esBrecha);
        assertThat(r.recomendacion().maximo()).isEqualTo(10);
        assertThat(r.recomendacion().puntaje()).isEqualTo(3);
        assertThat(r.respuestas()).hasSize(1);
        assertThat(r.respuestas().get(0).opciones()).extracting(ResultadoAutoevaluacionDTO.Opcion::idOpcion)
                .containsExactly(4);
    }

    @Test
    void sinValoracionDeOrigenNoHayDimensiones() {
        ResultadoAutoevaluacionDTO r = ResultadoAutoevaluacionCalculator.calcular(autoevaluacion(), List.of(), null,
                List.of(), UMBRAL);

        assertThat(r.valoracionOrigen()).isNull();
        assertThat(r.etapa()).isNull();
        assertThat(r.dimensiones()).isEmpty();
        assertThat(r.brechas()).isEmpty();
        assertThat(r.recomendacion()).isNull();
    }

    @Test
    void unaDimensionIgualAlUmbralNoEsBrecha() {
        Respuesta valoracion = new Respuesta();
        valoracion.setId(24);

        ResultadoAutoevaluacionDTO r = ResultadoAutoevaluacionCalculator.calcular(autoevaluacion(), List.of(),
                valoracion, List.of(escala(1, 5, 2), escala(2, 5, 1)), UMBRAL);

        assertThat(r.dimensiones()).extracting(Dimension::esBrecha).containsExactly(false, true);
    }

    /** Límites de la etapa con umbral 2.0: CRITICA &lt; 2.0 &lt;= EN_DESARROLLO &lt; 4.0 &lt;= CONSOLIDADA */
    @ParameterizedTest
    @CsvSource({
            "1.0, CRITICA", "1.9999, CRITICA", "2.0, EN_DESARROLLO", "2.0001, EN_DESARROLLO",
            "3.9999, EN_DESARROLLO", "4.0, CONSOLIDADA", "5.0, CONSOLIDADA"
    })
    void limitesDeLaEtapa(String promedio, String etapa) {
        assertThat(ResultadoAutoevaluacionCalculator.etapa(new BigDecimal(promedio), UMBRAL).codigo()).isEqualTo(etapa);
    }

    private static Respuesta autoevaluacion() {
        Emprendimientos e = new Emprendimientos();
        e.setId(5);
        e.setNombreComercial("Café");
        Respuesta r = new Respuesta();
        r.setId(25);
        r.setEsAutoEvaluacion(true);
        r.setEmprendimientos(e);
        return r;
    }

    private static OpcionRespuesta escala(long idPregunta, int escala, int valor) {
        Pregunta p = new Pregunta();
        p.setIdPregunta(idPregunta);
        p.setPregunta("Criterio " + idPregunta);
        p.setTipo("ESCALA");
        p.setNumeroRespuestas(escala);
        OpcionRespuesta r = new OpcionRespuesta();
        r.setPregunta(p);
        r.setValorescala(valor);
        return r;
    }

    private static OpcionRespuesta multiple(long idPregunta, Opciones opcion) {
        Pregunta p = new Pregunta();
        p.setIdPregunta(idPregunta);
        p.setPregunta("¿Causa?");
        p.setTipo("MULTIPLE");
        OpcionRespuesta r = new OpcionRespuesta();
        r.setPregunta(p);
        r.setOpciones(opcion);
        return r;
    }
}
