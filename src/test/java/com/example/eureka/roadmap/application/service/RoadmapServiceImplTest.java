package com.example.eureka.roadmap.application.service;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.consentimiento.domain.exception.ConsentimientoRequeridoException;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.ia.domain.model.ContextoEmprendimientoIa;
import com.example.eureka.ia.domain.model.OrigenRespuestaIa;
import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.ResultadoIa;
import com.example.eureka.ia.domain.model.TipoFallaIa;
import com.example.eureka.ia.port.in.ContextoIaService;
import com.example.eureka.ia.port.in.ServicioIa;
import com.example.eureka.ia.port.out.IIndicadoresIaRepository;
import com.example.eureka.roadmap.domain.model.CompletadaPor;
import com.example.eureka.roadmap.domain.model.EstadoTarea;
import com.example.eureka.roadmap.domain.model.HitoRoadmap;
import com.example.eureka.roadmap.domain.model.Retroalimentacion;
import com.example.eureka.roadmap.domain.model.Roadmap;
import com.example.eureka.roadmap.domain.model.RoadmapTarea;
import com.example.eureka.roadmap.domain.model.RoadmapVersion;
import com.example.eureka.roadmap.domain.service.ConstructorRoadmap;
import com.example.eureka.roadmap.infrastructure.dto.response.MisRoadmapsDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.RoadmapDetalleDTO;
import com.example.eureka.roadmap.infrastructure.mapper.RoadmapMapper;
import com.example.eureka.roadmap.port.out.IRoadmapRepository;
import com.example.eureka.roadmap.port.out.IRoadmapTareaRepository;
import com.example.eureka.roadmap.port.out.IRoadmapVersionRepository;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.util.SecurityUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static com.example.eureka.ia.soporte.ContextosDePrueba.emprendimiento;
import static com.example.eureka.ia.soporte.ContextosDePrueba.indicadores;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Generación, regeneración y seguimiento del roadmap (RF-12 a RF-17): solo el dueño o un ADMINISTRADOR
 * (RNF-03), con el consentimiento del dueño (RF-38) y sin regenerar nunca por su cuenta (RF-14).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RoadmapServiceImplTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T15:00:00Z");

    @Mock
    private IRoadmapRepository heredados;
    @Mock
    private IRoadmapVersionRepository versiones;
    @Mock
    private IRoadmapTareaRepository tareas;
    @Mock
    private IEmprendimientosRepository emprendimientos;
    @Mock
    private IIndicadoresIaRepository indicadoresRepository;
    @Mock
    private ContextoIaService contextoIaService;
    @Mock
    private ServicioIa servicioIa;
    @Mock
    private RoadmapPersistencia persistencia;
    @Mock
    private SecurityUtils securityUtils;

    private RoadmapServiceImpl servicio;
    private Emprendimientos emp;
    private ContextoEmprendimientoIa contexto;
    private final AtomicLong ids = new AtomicLong(100);

    @BeforeEach
    void setUp() {
        servicio = new RoadmapServiceImpl(heredados, versiones, tareas, emprendimientos, indicadoresRepository,
                contextoIaService, servicioIa, persistencia, new RoadmapMapper(new ObjectMapper().findAndRegisterModules()),
                securityUtils, Clock.fixed(AHORA, ZoneOffset.UTC));
        Usuarios dueno = new Usuarios();
        dueno.setId(7);
        emp = new Emprendimientos();
        emp.setId(3);
        emp.setNombreComercial("Café del Campus");
        emp.setEstadoEmprendimiento("PUBLICADO");
        emp.setUsuarios(dueno);
        when(emprendimientos.findById(3)).thenReturn(Optional.of(emp));
        // 9 valoraciones: VALORACIONES_5 y PRIMERA_VALORACION se cumplen; VISUALIZACIONES_50 no (10 vistas)
        contexto = emprendimiento(3, "Café del Campus", indicadores(10, 9, "4.30", 0));
        when(contextoIaService.contextoDeEmprendimiento(emp)).thenReturn(contexto);
        when(versiones.findFirstByIdEmprendimientoAndVigenteTrue(3)).thenReturn(Optional.empty());
        when(heredados.findByEmprendimientoOrderByFechaCreacionDescIdDesc(emp)).thenReturn(List.of());
        when(persistencia.guardarNueva(any())).thenAnswer(inv -> conIds(inv.getArgument(0)));
        when(tareas.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    // ---------------------------------------------------------------- generar (RF-12, RF-13)

    @Test
    void elDuenoGeneraSuRoadmapConSuConsentimientoYLasTareasPorHitoSeCierranSolas() {
        sesionDe(7, false);
        when(servicioIa.generarRoadmap(eq(7), any())).thenReturn(resultado(false));

        RoadmapDetalleDTO r = servicio.generar(3);

        assertThat(r.version()).isEqualTo(1);
        assertThat(r.origen()).isEqualTo("IA");
        assertThat(r.degradado()).isFalse();
        assertThat(r.fases()).hasSize(2);
        RoadmapDetalleDTO.TareaDTO valoraciones = r.fases().get(0).tareas().get(0);
        assertThat(valoraciones.tipoVerificacion()).isEqualTo("HITO");
        assertThat(valoraciones.estado()).isEqualTo("COMPLETADA");
        assertThat(valoraciones.completadaPor()).isEqualTo("SISTEMA");
        assertThat(r.fases().get(0).tareas().get(1).tipoVerificacion()).isEqualTo("MANUAL");
        assertThat(r.fases().get(1).tareas().get(0).estado()).isEqualTo("PENDIENTE");
        assertThat(r.avance().completadas()).isEqualTo(1);
        assertThat(r.avance().porcentaje()).isEqualTo(33.3);
        assertThat(r.faseActual().nombre()).isEqualTo("Validación");
        // La solicitud a la IA lleva el contexto del emprendimiento y el catálogo de hitos
        verify(servicioIa).generarRoadmap(eq(7), eq(new com.example.eureka.ia.domain.model.SolicitudRoadmapIa(
                contexto, HitoRoadmap.paraIa())));
    }

    @Test
    void unAdministradorGeneraConElConsentimientoDelDuenoNoElSuyo() {
        sesionDe(2, true);
        when(servicioIa.generarRoadmap(eq(7), any())).thenReturn(resultado(false));

        servicio.generar(3);

        verify(servicioIa).generarRoadmap(eq(7), any());
        ArgumentCaptor<RoadmapVersion> captor = ArgumentCaptor.forClass(RoadmapVersion.class);
        verify(persistencia).guardarNueva(captor.capture());
        assertThat(captor.getValue().getIdUsuarioSolicitante()).isEqualTo(2);
    }

    @Test
    void otroEmprendedorRecibe403YNoSeEnviaNadaALaIa() {
        sesionDe(9, false);

        assertThatThrownBy(() -> servicio.generar(3)).isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> servicio.regenerar(3)).isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> servicio.obtener(3)).isInstanceOf(AccesoDenegadoException.class);
        verifyNoInteractions(servicioIa);
        verify(persistencia, never()).guardarNueva(any());
    }

    @Test
    void sinConsentimientoNoSeGuardaNingunRoadmap() {
        sesionDe(7, false);
        when(servicioIa.generarRoadmap(eq(7), any())).thenThrow(new ConsentimientoRequeridoException());

        assertThatThrownBy(() -> servicio.generar(3)).isInstanceOf(ConsentimientoRequeridoException.class);
        verify(persistencia, never()).guardarNueva(any());
    }

    @Test
    void generarConUnRoadmapVigenteDa409() {
        sesionDe(7, false);
        when(versiones.findFirstByIdEmprendimientoAndVigenteTrue(3)).thenReturn(Optional.of(version(resultado(false))));

        assertThatThrownBy(() -> servicio.generar(3))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(409);
                    assertThat(e.getCodigo()).isEqualTo("CONFLICTO");
                });
        verifyNoInteractions(servicioIa);
    }

    @Test
    void unEmprendimientoInexistenteDevuelve404() {
        sesionDe(7, false);
        when(emprendimientos.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.generar(99)).isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> servicio.obtener(99)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------------------------------------------------------------- falla del proveedor (RF-15)

    @Test
    void unRoadmapDegradadoSeGuardaYMuestraElMensajeDeContingencia() {
        sesionDe(7, false);
        when(servicioIa.generarRoadmap(eq(7), any())).thenReturn(resultado(true));

        RoadmapDetalleDTO r = servicio.generar(3);

        assertThat(r.degradado()).isTrue();
        assertThat(r.origen()).isEqualTo("PLANTILLA");
        assertThat(r.mensajeContingencia()).startsWith("El asistente de IA tardó demasiado");
    }

    // ---------------------------------------------------------------- regenerar (RF-14)

    @Test
    void regenerarCreaLaVersionSiguienteSinBorrarLaAnterior() {
        sesionDe(7, false);
        when(versiones.ultimoNumeroVersion(3)).thenReturn(2);
        when(servicioIa.generarRoadmap(eq(7), any())).thenReturn(resultado(false));

        RoadmapDetalleDTO r = servicio.regenerar(3);

        assertThat(r.version()).isEqualTo(3);
        verify(persistencia).guardarNueva(any());
        verify(versiones, never()).delete(any());
    }

    @Test
    void consultarElRoadmapNuncaLlamaALaIaYCierraLasTareasDeHitosCumplidos() {
        sesionDe(7, false);
        RoadmapVersion vigente = conIds(version(resultado(false)));
        when(versiones.findFirstByIdEmprendimientoAndVigenteTrue(3)).thenReturn(Optional.of(vigente));

        RoadmapDetalleDTO r = servicio.obtener(3);

        assertThat(r.fases().get(0).tareas().get(0).estado()).isEqualTo("COMPLETADA");
        verify(tareas).saveAll(any());
        verifyNoInteractions(servicioIa);
    }

    @Test
    void sinRoadmapElGetDa404RoadmapNoGenerado() {
        sesionDe(7, false);

        assertThatThrownBy(() -> servicio.obtener(3)).isInstanceOfSatisfying(BusinessException.class, e -> {
            assertThat(e.getStatus().value()).isEqualTo(404);
            assertThat(e.getCodigo()).isEqualTo("ROADMAP_NO_GENERADO");
        });
    }

    @Test
    void unRoadmapHeredadoSeMuestraSinSeguimiento() {
        sesionDe(7, false);
        Roadmap viejo = new Roadmap();
        viejo.setId(1);
        viejo.setContenido("[{\"fase\":\"Idea\",\"ideas\":[\"Investigar el mercado\",\"Definir el cliente\"]}]");
        viejo.setFechaCreacion(LocalDateTime.of(2026, 2, 1, 10, 0));
        when(heredados.findByEmprendimientoOrderByFechaCreacionDescIdDesc(emp)).thenReturn(List.of(viejo));

        RoadmapDetalleDTO r = servicio.obtener(3);

        assertThat(r.origen()).isEqualTo("HEREDADO");
        assertThat(r.id()).isNull();
        assertThat(r.fases().get(0).tareas()).extracting(RoadmapDetalleDTO.TareaDTO::titulo)
                .containsExactly("Investigar el mercado", "Definir el cliente");
        assertThat(r.avance().totalTareas()).isEqualTo(2);
    }

    @Test
    void elSaveObsoletoDevuelveElHeredadoSinLlamarALaIa() {
        sesionDe(7, false);
        Roadmap viejo = new Roadmap();
        viejo.setContenido("no es json");
        when(heredados.findByEmprendimientoOrderByFechaCreacionDescIdDesc(emp)).thenReturn(List.of(viejo));

        assertThat(servicio.obtenerOGenerar(3).origen()).isEqualTo("HEREDADO");
        verifyNoInteractions(servicioIa);
    }

    // ---------------------------------------------------------------- tareas (RF-13, RF-17)

    @Test
    void elDuenoMarcaUnaTareaManualYRecibeElAvanceRecalculado() {
        sesionDe(7, false);
        RoadmapTarea manual = tareaDe(conIds(version(resultado(false))), 0, 1);
        when(tareas.findById(manual.getId())).thenReturn(Optional.of(manual));

        RoadmapDetalleDTO.TareaActualizadaDTO r = servicio.cambiarEstadoTarea(manual.getId(), EstadoTarea.COMPLETADA);

        assertThat(r.estado()).isEqualTo("COMPLETADA");
        assertThat(r.completadaPor()).isEqualTo(CompletadaPor.EMPRENDEDOR.name());
        assertThat(r.fechaCompletada()).isEqualTo(AHORA);
        assertThat(r.avanceFase().completadas()).isEqualTo(1);
        assertThat(r.avanceRoadmap().totalTareas()).isEqualTo(3);

        assertThat(servicio.cambiarEstadoTarea(manual.getId(), EstadoTarea.PENDIENTE).estado()).isEqualTo("PENDIENTE");
    }

    @Test
    void unaTareaDeHitoNoSePuedeMarcarAMano() {
        sesionDe(7, false);
        RoadmapTarea hito = tareaDe(conIds(version(resultado(false))), 0, 0);
        when(tareas.findById(hito.getId())).thenReturn(Optional.of(hito));

        assertThatThrownBy(() -> servicio.cambiarEstadoTarea(hito.getId(), EstadoTarea.COMPLETADA))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(409);
                    assertThat(e.getCodigo()).isEqualTo("TAREA_AUTOMATICA");
                });
        verify(tareas, never()).save(any());
    }

    @Test
    void unaTareaAjenaDa403YUnaDeVersionAnteriorDa409() {
        RoadmapVersion version = conIds(version(resultado(false)));
        RoadmapTarea manual = tareaDe(version, 0, 1);
        when(tareas.findById(manual.getId())).thenReturn(Optional.of(manual));

        sesionDe(9, false);
        assertThatThrownBy(() -> servicio.cambiarEstadoTarea(manual.getId(), EstadoTarea.COMPLETADA))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> servicio.registrarRetroalimentacion(manual.getId(), Retroalimentacion.UTIL))
                .isInstanceOf(AccesoDenegadoException.class);

        sesionDe(7, false);
        version.setVigente(false);
        assertThatThrownBy(() -> servicio.cambiarEstadoTarea(manual.getId(), EstadoTarea.COMPLETADA))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus().value()).isEqualTo(409));
    }

    @Test
    void unaTareaInexistenteDa404() {
        sesionDe(7, false);
        when(tareas.findById(555L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.registrarRetroalimentacion(555L, Retroalimentacion.UTIL))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void laRetroalimentacionSeRegistraYSePuedeQuitar() {
        sesionDe(7, false);
        RoadmapTarea hito = tareaDe(conIds(version(resultado(false))), 0, 0);
        when(tareas.findById(hito.getId())).thenReturn(Optional.of(hito));

        assertThat(servicio.registrarRetroalimentacion(hito.getId(), Retroalimentacion.NO_APLICA).retroalimentacion())
                .isEqualTo("NO_APLICA");
        assertThat(hito.getFechaRetroalimentacion()).isEqualTo(AHORA);
        assertThat(servicio.registrarRetroalimentacion(hito.getId(), null).retroalimentacion()).isNull();
        assertThat(hito.getFechaRetroalimentacion()).isNull();
    }

    // ---------------------------------------------------------------- mis roadmaps (RF-16)

    @Test
    void misRoadmapsSoloIncluyeLosEmprendimientosDelUsuario() {
        sesionDe(7, false);
        Usuarios otro = new Usuarios();
        otro.setId(9);
        Emprendimientos ajeno = new Emprendimientos();
        ajeno.setId(4);
        ajeno.setUsuarios(otro);
        Emprendimientos sinRoadmap = new Emprendimientos();
        sinRoadmap.setId(6);
        sinRoadmap.setNombreComercial("Huerto");
        sinRoadmap.setUsuarios(emp.getUsuarios());
        when(indicadoresRepository.findByUsuarios_IdOrderByIdAsc(7)).thenReturn(List.of(emp, ajeno, sinRoadmap));
        when(versiones.findFirstByIdEmprendimientoAndVigenteTrue(3)).thenReturn(Optional.of(conIds(version(resultado(false)))));
        when(versiones.findFirstByIdEmprendimientoAndVigenteTrue(6)).thenReturn(Optional.empty());

        MisRoadmapsDTO r = servicio.misRoadmaps();

        assertThat(r.emprendimientos()).extracting(MisRoadmapsDTO.EmprendimientoDTO::idEmprendimiento).containsExactly(3, 6);
        assertThat(r.emprendimientos().get(0).roadmap().avance().completadas()).isEqualTo(1);
        assertThat(r.emprendimientos().get(1).roadmap()).isNull();
        assertThat(r.avanceGlobal().totalTareas()).isEqualTo(3);
    }

    @Test
    void elCatalogoDeHitosTieneTodosLosHitos() {
        assertThat(servicio.hitos()).hasSize(HitoRoadmap.values().length);
    }

    // ---------------------------------------------------------------- utilidades

    private void sesionDe(int id, boolean administrador) {
        when(securityUtils.getIdUsuarioAutenticado()).thenReturn(id);
        when(securityUtils.esAdministrador()).thenReturn(administrador);
    }

    /** Fase 1: VALORACIONES_5 (se cumple) y una manual; fase 2: VISUALIZACIONES_50 (no se cumple) */
    private static ResultadoIa<PlanRoadmapIa> resultado(boolean degradado) {
        PlanRoadmapIa plan = new PlanRoadmapIa(List.of(
                new PlanRoadmapIa.Fase("Validación", "Validar", List.of(
                        new PlanRoadmapIa.Tarea("Llegar a 5 valoraciones", "d", "VALORACIONES_5"),
                        new PlanRoadmapIa.Tarea("Definir el cliente ideal", "d", null))),
                new PlanRoadmapIa.Fase("Crecimiento", "Crecer", List.of(
                        new PlanRoadmapIa.Tarea("Llegar a 50 visualizaciones", "d", "VISUALIZACIONES_50")))));
        return degradado
                ? new ResultadoIa<>(plan, OrigenRespuestaIa.PLANTILLA, true, TipoFallaIa.TIEMPO_AGOTADO,
                TipoFallaIa.TIEMPO_AGOTADO.mensajeContingencia(com.example.eureka.ia.domain.model.ModuloIa.ROADMAP),
                "plantilla", "plantilla-base-v1")
                : new ResultadoIa<>(plan, OrigenRespuestaIa.IA, false, null, null, "anthropic", "claude-opus-5-5");
    }

    private static RoadmapVersion version(ResultadoIa<PlanRoadmapIa> resultado) {
        return ConstructorRoadmap.construir(resultado, 3, 1, 7, AHORA);
    }

    private RoadmapVersion conIds(RoadmapVersion v) {
        v.setId(ids.incrementAndGet());
        v.getFases().forEach(f -> {
            f.setId(ids.incrementAndGet());
            f.getTareas().forEach(t -> t.setId(ids.incrementAndGet()));
        });
        return v;
    }

    private static RoadmapTarea tareaDe(RoadmapVersion v, int fase, int tarea) {
        return v.getFases().get(fase).getTareas().get(tarea);
    }
}
