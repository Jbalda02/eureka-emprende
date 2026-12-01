package com.example.eureka.ia.domain.service;

import com.example.eureka.ia.domain.model.ContextoEmprendimientoIa;
import com.example.eureka.ia.domain.model.ContextoUsuarioIa;
import com.example.eureka.ia.domain.model.MensajeIa;
import com.example.eureka.ia.domain.model.ModuloIa;
import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.ProveedorIaException;
import com.example.eureka.ia.domain.model.RolMensajeIa;
import com.example.eureka.ia.domain.model.SolicitudAsistenteIa;
import com.example.eureka.ia.domain.model.SolicitudRoadmapIa;
import com.example.eureka.ia.domain.model.TipoFallaIa;
import com.example.eureka.roadmap.domain.model.HitoRoadmap;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.example.eureka.ia.soporte.ContextosDePrueba.basico;
import static com.example.eureka.ia.soporte.ContextosDePrueba.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Prompts, esquema, validación y plantillas (RF-15, RF-19, RNF-17) */
class DominioIaTest {

    private static final Set<String> HITOS = HitoRoadmap.paraIa().stream().map(h -> h.codigo()).collect(Collectors.toSet());

    @Test
    void elPromptDelRoadmapLlevaLosIndicadoresYLosHitosPeroNingunDatoPersonal() {
        String prompt = PromptsIa.solicitudRoadmap(new SolicitudRoadmapIa(basico(), HitoRoadmap.paraIa()));

        assertThat(prompt).contains("Café del Campus", "Visualizaciones: 161", "Valoraciones recibidas: 9",
                "promedio 4,3 de 5", "Alimentos", "VALORACIONES_5", "Atención al cliente");
        assertThat(prompt).doesNotContain("@", "contraseña", "password", "token");
    }

    @Test
    void elPromptDelAsistenteSoloIncluyeElEmprendimientoEnFoco() {
        ContextoEmprendimientoIa otro = new ContextoEmprendimientoIa(4, "Huerto", "BORRADOR", null, null, null, null,
                null, null, null);
        ContextoUsuarioIa contexto = new ContextoUsuarioIa(null, List.of(basico(), otro), 4);

        String sistema = PromptsIa.sistemaAsistente(contexto);

        assertThat(sistema).contains("Huerto").doesNotContain("Café del Campus");
    }

    @Test
    void elHistorialEmpiezaConUsuarioAlternaYTerminaConAsistente() {
        List<MensajeIa> historial = List.of(
                new MensajeIa(RolMensajeIa.ASISTENTE, "huérfano"),
                new MensajeIa(RolMensajeIa.USUARIO, "a"),
                new MensajeIa(RolMensajeIa.ASISTENTE, "b"),
                new MensajeIa(RolMensajeIa.USUARIO, "c"));

        List<MensajeIa> alternado = PromptsIa.historialAlternado(historial);

        assertThat(alternado).extracting(MensajeIa::contenido).containsExactly("a", "b");
    }

    @Test
    void elHistorialSeLimitaALosUltimos10Turnos() {
        List<MensajeIa> largo = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            largo.add(new MensajeIa(i % 2 == 0 ? RolMensajeIa.USUARIO : RolMensajeIa.ASISTENTE, "m" + i));
        }

        List<MensajeIa> alternado = PromptsIa.historialAlternado(largo);

        assertThat(alternado).hasSize(10);
        assertThat(alternado.get(0).rol()).isEqualTo(RolMensajeIa.USUARIO);
        assertThat(alternado.get(9).contenido()).isEqualTo("m29");
    }

    @Test
    @SuppressWarnings("unchecked")
    void elEsquemaEsEstrictoYOfreceLosHitosMasNinguno() {
        Map<String, Object> esquema = EsquemaRoadmapIa.esquema(HitoRoadmap.paraIa());

        assertThat(esquema).containsEntry("additionalProperties", false).containsEntry("required", List.of("fases"));
        Map<String, Object> fase = (Map<String, Object>) ((Map<String, Object>) ((Map<String, Object>) esquema
                .get("properties")).get("fases")).get("items");
        Map<String, Object> tarea = (Map<String, Object>) ((Map<String, Object>) ((Map<String, Object>) fase
                .get("properties")).get("tareas")).get("items");
        Map<String, Object> hito = (Map<String, Object>) ((Map<String, Object>) tarea.get("properties")).get("hito");
        assertThat((List<String>) hito.get("enum")).contains("PERFIL_COMPLETO", "NINGUNO");
    }

    @Test
    void elValidadorLimpiaRecortaYDejaManualesLosHitosDesconocidos() {
        PlanRoadmapIa plan = new PlanRoadmapIa(List.of(
                new PlanRoadmapIa.Fase(" ", "sin nombre", List.of(new PlanRoadmapIa.Tarea("t", null, null))),
                new PlanRoadmapIa.Fase("Validación", "", List.of(
                        new PlanRoadmapIa.Tarea("x".repeat(300), "d", "valoraciones_5"),
                        new PlanRoadmapIa.Tarea("", "vacía", null),
                        new PlanRoadmapIa.Tarea("Otra", "d", "INVENTADO")))));

        PlanRoadmapIa limpio = ValidadorPlanRoadmap.sanear(plan, HITOS);

        assertThat(limpio.fases()).hasSize(1);
        assertThat(limpio.fases().get(0).objetivo()).isNull();
        assertThat(limpio.fases().get(0).tareas()).hasSize(2);
        assertThat(limpio.fases().get(0).tareas().get(0).titulo()).hasSize(200);
        assertThat(limpio.fases().get(0).tareas().get(0).hito()).isEqualTo("VALORACIONES_5");
        assertThat(limpio.fases().get(0).tareas().get(1).hito()).isNull();
    }

    @Test
    void unPlanSinFasesUtilesEsUnaRespuestaInvalida() {
        assertThatThrownBy(() -> ValidadorPlanRoadmap.sanear(new PlanRoadmapIa(List.of()), HITOS))
                .isInstanceOfSatisfying(ProveedorIaException.class,
                        e -> assertThat(e.getTipo()).isEqualTo(TipoFallaIa.RESPUESTA_INVALIDA));
        assertThatThrownBy(() -> ValidadorPlanRoadmap.sanear(null, HITOS)).isInstanceOf(ProveedorIaException.class);
    }

    @Test
    void laPlantillaDelRoadmapEsDeterministaYUsaSoloHitosConocidos() {
        SolicitudRoadmapIa solicitud = new SolicitudRoadmapIa(basico(), HitoRoadmap.paraIa());

        PlanRoadmapIa uno = PlantillaRoadmapIa.generar(solicitud);
        PlanRoadmapIa dos = PlantillaRoadmapIa.generar(solicitud);

        assertThat(uno).isEqualTo(dos);
        assertThat(uno.fases()).hasSize(5);
        assertThat(uno.fases().stream().flatMap(f -> f.tareas().stream()).map(PlanRoadmapIa.Tarea::hito)
                .filter(h -> h != null)).allMatch(HITOS::contains);
        assertThat(ValidadorPlanRoadmap.sanear(uno, HITOS)).isEqualTo(uno);
        assertThat(uno.fases().get(3).tareas().get(0).titulo()).contains("Atención al cliente");
    }

    @Test
    void laPlantillaDelAsistenteRespondeConLosDatosReales() {
        ContextoUsuarioIa contexto = usuario(basico());

        assertThat(responder(contexto, "¿Cómo van mis VISUALIZACIONES?")).contains("161 visualizaciones");
        assertThat(responder(contexto, "que dicen las valoraciones")).contains("9 valoraciones", "4,3");
        assertThat(responder(contexto, "¿Qué debo mejorar según la autoevaluación?")).contains("Atención al cliente");
        assertThat(responder(contexto, "¿Cuál es mi siguiente paso?")).contains("aún no tiene roadmap");
        assertThat(responder(contexto, "hola")).contains("Puedes preguntarme");
    }

    @Test
    void laPlantillaDelAsistenteSinEmprendimientosLoDice() {
        assertThat(responder(usuario(), "hola")).contains("Aún no tienes emprendimientos");
    }

    @Test
    void cadaFallaTieneUnMensajeDeContingenciaPorModulo() {
        for (TipoFallaIa tipo : TipoFallaIa.values()) {
            assertThat(tipo.mensajeContingencia(ModuloIa.ROADMAP)).contains("roadmap base");
            assertThat(tipo.mensajeContingencia(ModuloIa.ASISTENTE)).contains("respuesta básica");
        }
        assertThat(TipoFallaIa.TIEMPO_AGOTADO.mensajeContingencia(ModuloIa.ROADMAP)).startsWith("El asistente de IA tardó");
    }

    private static String responder(ContextoUsuarioIa contexto, String pregunta) {
        return PlantillaAsistenteIa.responder(new SolicitudAsistenteIa(contexto, List.of(), pregunta));
    }
}
