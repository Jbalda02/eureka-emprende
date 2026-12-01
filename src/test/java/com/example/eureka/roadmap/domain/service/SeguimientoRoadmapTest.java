package com.example.eureka.roadmap.domain.service;

import com.example.eureka.ia.domain.model.AvanceRoadmapIa;
import com.example.eureka.ia.domain.model.OrigenRespuestaIa;
import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.ResultadoIa;
import com.example.eureka.roadmap.domain.model.CompletadaPor;
import com.example.eureka.roadmap.domain.model.HitoRoadmap;
import com.example.eureka.roadmap.domain.model.RoadmapTarea;
import com.example.eureka.roadmap.domain.model.RoadmapVersion;
import com.example.eureka.roadmap.domain.model.TipoVerificacion;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static com.example.eureka.ia.soporte.ContextosDePrueba.emprendimiento;
import static com.example.eureka.ia.soporte.ContextosDePrueba.indicadores;
import static org.assertj.core.api.Assertions.assertThat;

/** Clasificación de tareas y cierre automático por hitos (T5.5, RF-13) */
class SeguimientoRoadmapTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T15:00:00Z");

    @Test
    void lasTareasConHitoConocidoSonHitoYElRestoManual() {
        RoadmapVersion v = version();

        assertThat(v.tareas()).extracting(RoadmapTarea::getTipoVerificacion)
                .containsExactly(TipoVerificacion.HITO, TipoVerificacion.MANUAL, TipoVerificacion.MANUAL, TipoVerificacion.HITO);
        assertThat(v.tareas().get(0).getHito()).isEqualTo(HitoRoadmap.PRIMERA_VALORACION);
        assertThat(v.tareas().get(2).getHito()).isNull();
    }

    @Test
    void soloSeCierranLasTareasCuyoHitoSeCumpleYNoSeReabren() {
        RoadmapVersion v = version();

        List<RoadmapTarea> cerradas = SeguimientoRoadmap.aplicarHitos(v,
                emprendimiento(1, "X", indicadores(49, 1, null, 0)), AHORA);

        assertThat(cerradas).hasSize(1);
        assertThat(cerradas.get(0).getCompletadaPor()).isEqualTo(CompletadaPor.SISTEMA);
        assertThat(cerradas.get(0).getFechaCompletada()).isEqualTo(AHORA);
        // Si el indicador baja, la tarea sigue completada; aplicar otra vez no cierra nada nuevo
        assertThat(SeguimientoRoadmap.aplicarHitos(v, emprendimiento(1, "X", indicadores(0, 0, null, 0)), AHORA)).isEmpty();
        assertThat(v.tareas().get(0).completada()).isTrue();
        assertThat(SeguimientoRoadmap.aplicarHitos(v, emprendimiento(1, "X", indicadores(50, 1, null, 0)), AHORA)).hasSize(1);
    }

    @Test
    void elAvanceLaFaseActualYLaSiguienteTarea() {
        RoadmapVersion v = version();
        SeguimientoRoadmap.aplicarHitos(v, emprendimiento(1, "X", indicadores(0, 1, null, 0)), AHORA);

        assertThat(SeguimientoRoadmap.avance(v.tareas())).isEqualTo(new SeguimientoRoadmap.Avance(4, 1, 25.0));
        assertThat(SeguimientoRoadmap.faseActual(v).orElseThrow().getNombre()).isEqualTo("Validación");
        assertThat(SeguimientoRoadmap.siguienteTarea(v).orElseThrow().getTitulo()).isEqualTo("Hablar con clientes");
        assertThat(SeguimientoRoadmap.avance(List.of())).isEqualTo(new SeguimientoRoadmap.Avance(0, 0, 0.0));
    }

    @Test
    void conTodoCompletadoNoHayFaseActual() {
        RoadmapVersion v = version();
        v.tareas().forEach(t -> t.completar(CompletadaPor.EMPRENDEDOR, AHORA));

        assertThat(SeguimientoRoadmap.faseActual(v)).isEmpty();
        assertThat(SeguimientoRoadmap.siguienteTarea(v)).isEmpty();
        assertThat(SeguimientoRoadmap.avance(v.tareas()).porcentaje()).isEqualTo(100.0);
    }

    @Test
    void elAvanceParaLaIaCuentaLosHitosCumplidosSinModificarNada() {
        RoadmapVersion v = version();

        AvanceRoadmapIa avance = SeguimientoRoadmap.paraIa(v, emprendimiento(1, "X", indicadores(60, 1, null, 0)));

        assertThat(avance.completadas()).isEqualTo(2);
        assertThat(avance.proximasTareas()).containsExactly("Hablar con clientes", "Definir precios");
        assertThat(v.tareas()).noneMatch(RoadmapTarea::completada);
    }

    private static RoadmapVersion version() {
        PlanRoadmapIa plan = new PlanRoadmapIa(List.of(
                new PlanRoadmapIa.Fase("Validación", "o", List.of(
                        new PlanRoadmapIa.Tarea("Primera valoración", null, "PRIMERA_VALORACION"),
                        new PlanRoadmapIa.Tarea("Hablar con clientes", null, "NINGUNO"))),
                new PlanRoadmapIa.Fase("Crecimiento", "o", List.of(
                        new PlanRoadmapIa.Tarea("Definir precios", null, "INVENTADO"),
                        new PlanRoadmapIa.Tarea("50 visualizaciones", null, "VISUALIZACIONES_50")))));
        return ConstructorRoadmap.construir(new ResultadoIa<>(plan, OrigenRespuestaIa.IA, false, null, null, "anthropic",
                "claude-opus-5-5"), 1, 1, 7, AHORA);
    }
}
