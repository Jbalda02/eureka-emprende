package com.example.eureka.roadmap.domain.model;

import com.example.eureka.ia.domain.model.ContextoEmprendimientoIa;
import com.example.eureka.ia.domain.model.IndicadoresIa;
import com.example.eureka.ia.domain.model.PerfilIa;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static com.example.eureka.ia.soporte.ContextosDePrueba.emprendimiento;
import static com.example.eureka.ia.soporte.ContextosDePrueba.indicadores;
import static org.assertj.core.api.Assertions.assertThat;

/** Hitos verificables con valores límite (RF-13, Entregable 04) */
class HitoRoadmapTest {

    @ParameterizedTest
    @CsvSource({"4,false", "5,true", "6,true"})
    void valoraciones5SeCumpleAlLlegarA5(long valoraciones, boolean esperado) {
        assertThat(HitoRoadmap.VALORACIONES_5.alcanzado(ctx(indicadores(0, valoraciones, null, 0)))).isEqualTo(esperado);
    }

    @ParameterizedTest
    @CsvSource({"49,false", "50,true", "51,true"})
    void visualizaciones50SeCumpleAlLlegarA50(long vistas, boolean esperado) {
        assertThat(HitoRoadmap.VISUALIZACIONES_50.alcanzado(ctx(indicadores(vistas, 0, null, 0)))).isEqualTo(esperado);
    }

    @ParameterizedTest
    @CsvSource({"3.99,false", "4.0,true", "4.01,true", "5.0,true"})
    void promedio4SeCumpleCon4OMas(String promedio, boolean esperado) {
        assertThat(HitoRoadmap.PROMEDIO_4.alcanzado(ctx(indicadores(0, 1, promedio, 0)))).isEqualTo(esperado);
    }

    @Test
    void promedio4SinValoracionesNoSeCumple() {
        assertThat(HitoRoadmap.PROMEDIO_4.alcanzado(ctx(indicadores(0, 0, "5.0", 0)))).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"0,false", "1,true"})
    void primeraValoracionYAutoevaluacion(long cantidad, boolean esperado) {
        assertThat(HitoRoadmap.PRIMERA_VALORACION.alcanzado(ctx(indicadores(0, cantidad, null, 0)))).isEqualTo(esperado);
        assertThat(HitoRoadmap.AUTOEVALUACION_REALIZADA.alcanzado(ctx(indicadores(0, 0, null, cantidad)))).isEqualTo(esperado);
    }

    @Test
    void perfilCompletoExigeLosSeisAtributos() {
        ContextoEmprendimientoIa incompleto = new ContextoEmprendimientoIa(1, "X", "BORRADOR", null, null,
                new PerfilIa("Alimentos", "Idea", "Crecer", 2L, 1, null), IndicadoresIa.VACIOS, null, List.of(), null);

        assertThat(HitoRoadmap.PERFIL_COMPLETO.alcanzado(incompleto)).isFalse();
        assertThat(HitoRoadmap.PERFIL_COMPLETO.alcanzado(ctx(IndicadoresIa.VACIOS))).isTrue();
        assertThat(HitoRoadmap.EMPRENDIMIENTO_PUBLICADO.alcanzado(incompleto)).isFalse();
        assertThat(HitoRoadmap.DESCRIPCION_COMPLETA.alcanzado(incompleto)).isFalse();
    }

    @Test
    void qrImagenesYFotoSeLeenDeLosIndicadores() {
        IndicadoresIa con = new IndicadoresIa(0, 0, null, 0, null, true, 1, true);

        assertThat(HitoRoadmap.QR_ACTIVO.alcanzado(ctx(con))).isTrue();
        assertThat(HitoRoadmap.MULTIMEDIA_CARGADA.alcanzado(ctx(con))).isTrue();
        assertThat(HitoRoadmap.FOTO_PERFIL.alcanzado(ctx(con))).isTrue();
        assertThat(HitoRoadmap.QR_ACTIVO.alcanzado(ctx(IndicadoresIa.VACIOS))).isFalse();
    }

    @Test
    void codigosDesconocidosONingunoNoSonHitos() {
        assertThat(HitoRoadmap.desde("valoraciones_5")).contains(HitoRoadmap.VALORACIONES_5);
        assertThat(HitoRoadmap.desde("NINGUNO")).isEmpty();
        assertThat(HitoRoadmap.desde("INVENTADO")).isEmpty();
        assertThat(HitoRoadmap.desde(null)).isEmpty();
        assertThat(HitoRoadmap.paraIa()).hasSize(HitoRoadmap.values().length);
        assertThat(HitoRoadmap.PROMEDIO_OBJETIVO).isEqualByComparingTo(BigDecimal.valueOf(4));
    }

    private static ContextoEmprendimientoIa ctx(IndicadoresIa indicadores) {
        return emprendimiento(1, "X", indicadores);
    }
}
