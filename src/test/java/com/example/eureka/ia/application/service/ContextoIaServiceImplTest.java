package com.example.eureka.ia.application.service;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.autoevaluacion.infrastructure.dto.ResultadoAutoevaluacionDTO;
import com.example.eureka.autoevaluacion.port.in.AutoevaluacionService;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosDescripcionRepository;
import com.example.eureka.ia.domain.model.ContextoEmprendimientoIa;
import com.example.eureka.ia.domain.model.ContextoUsuarioIa;
import com.example.eureka.ia.port.out.IIndicadoresIaRepository;
import com.example.eureka.perfil.port.out.IPerfilEmprendedorRepository;
import com.example.eureka.roadmap.port.out.IRoadmapVersionRepository;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Contexto de la IA a partir de datos persistidos y filtrado por el usuario (T5.3, T5.8, RF-19, RNF-17) */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ContextoIaServiceImplTest {

    @Mock
    private IIndicadoresIaRepository indicadores;
    @Mock
    private IPerfilEmprendedorRepository perfiles;
    @Mock
    private IEmprendimientosDescripcionRepository descripciones;
    @Mock
    private AutoevaluacionService autoevaluacionService;
    @Mock
    private IRoadmapVersionRepository versiones;

    private ContextoIaServiceImpl servicio;

    @BeforeEach
    void setUp() {
        servicio = new ContextoIaServiceImpl(indicadores, perfiles, descripciones, autoevaluacionService, versiones,
                Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC));
        when(perfiles.findByUsuario_Id(any())).thenReturn(Optional.empty());
        when(descripciones.findByEmprendimientoId(anyInt())).thenReturn(List.of());
        when(versiones.findFirstByIdEmprendimientoAndVigenteTrue(any())).thenReturn(Optional.empty());
    }

    @Test
    void losIndicadoresSalenDeLasConsultasAgregadas() {
        Emprendimientos e = emprendimiento(3, 7, "foto.webp");
        when(indicadores.sumarVisualizaciones(3)).thenReturn(161L);
        when(indicadores.contarValoraciones(3)).thenReturn(9L);
        when(indicadores.promedioEstrellas(3)).thenReturn(4.28571);
        when(indicadores.contarAutoevaluaciones(3)).thenReturn(1L);
        when(indicadores.idsAutoevaluaciones(eq(3), any())).thenReturn(List.of(21));
        when(indicadores.contarQrActivos(3)).thenReturn(1L);
        when(indicadores.contarImagenes(3)).thenReturn(2L);
        when(autoevaluacionService.obtenerResultado(21, 7, false)).thenReturn(new ResultadoAutoevaluacionDTO(21, 3, "Café",
                null, BigDecimal.ONE, null, new ResultadoAutoevaluacionDTO.Etapa("VALIDACION", "Validación", "d"),
                List.of(), List.of(new ResultadoAutoevaluacionDTO.Dimension(1, "Atención", 2, 5, BigDecimal.TEN, true)),
                null, List.of()));

        ContextoEmprendimientoIa c = servicio.contextoDeEmprendimiento(e);

        assertThat(c.indicadores().visualizaciones()).isEqualTo(161);
        assertThat(c.indicadores().valoraciones()).isEqualTo(9);
        assertThat(c.indicadores().promedioEstrellas()).isEqualByComparingTo("4.29");
        assertThat(c.indicadores().qrActivo()).isTrue();
        assertThat(c.indicadores().imagenes()).isEqualTo(2);
        assertThat(c.indicadores().fotoPerfil()).isTrue();
        assertThat(c.etapaDiagnosticada()).isEqualTo("Validación");
        assertThat(c.brechas()).containsExactly("Atención");
    }

    @Test
    void siNoSePuedeInterpretarLaAutoevaluacionElContextoSigueSinElla() {
        when(indicadores.contarAutoevaluaciones(3)).thenReturn(1L);
        when(indicadores.idsAutoevaluaciones(eq(3), any())).thenReturn(List.of(21));
        when(autoevaluacionService.obtenerResultado(21, 7, false)).thenThrow(new AccesoDenegadoException("x"));

        ContextoEmprendimientoIa c = servicio.contextoDeEmprendimiento(emprendimiento(3, 7, null));

        assertThat(c.etapaDiagnosticada()).isNull();
        assertThat(c.brechas()).isEmpty();
        assertThat(c.indicadores().fotoPerfil()).isFalse();
    }

    @Test
    void elContextoDelUsuarioNuncaIncluyeEmprendimientosDeOtros() {
        when(indicadores.findByUsuarios_IdOrderByIdAsc(7)).thenReturn(List.of(emprendimiento(3, 7, null),
                emprendimiento(4, 9, null)));

        ContextoUsuarioIa c = servicio.contextoDeUsuario(7, null);

        assertThat(c.emprendimientos()).extracting(ContextoEmprendimientoIa::idEmprendimiento).containsExactly(3);
        verify(indicadores, never()).sumarVisualizaciones(4);
    }

    @Test
    void conFocoSoloSeArmaElEmprendimientoIndicado() {
        when(indicadores.findByUsuarios_IdOrderByIdAsc(7)).thenReturn(List.of(emprendimiento(3, 7, null),
                emprendimiento(5, 7, null)));

        ContextoUsuarioIa c = servicio.contextoDeUsuario(7, 5);

        assertThat(c.emprendimientos()).extracting(ContextoEmprendimientoIa::idEmprendimiento).containsExactly(5);
    }

    private static Emprendimientos emprendimiento(int id, int idDueno, String foto) {
        Usuarios dueno = new Usuarios();
        dueno.setId(idDueno);
        dueno.setCorreo("dueno@uees.test");
        dueno.setFotoPerfil(foto);
        Emprendimientos e = new Emprendimientos();
        e.setId(id);
        e.setNombreComercial("Emprendimiento " + id);
        e.setEstadoEmprendimiento("PUBLICADO");
        e.setUsuarios(dueno);
        return e;
    }
}
