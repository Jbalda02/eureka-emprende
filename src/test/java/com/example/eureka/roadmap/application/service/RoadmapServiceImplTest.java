package com.example.eureka.roadmap.application.service;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.consentimiento.domain.exception.ConsentimientoRequeridoException;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosDescripcionRepository;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.roadmap.domain.model.Roadmap;
import com.example.eureka.roadmap.infrastructure.dto.RoadmapDTO;
import com.example.eureka.roadmap.port.out.IRoadmapRepository;
import com.example.eureka.shared.config.openapi.GPTRoadmap;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.util.SecurityUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Generación del roadmap: solo el dueño o un ADMINISTRADOR (RNF-03) y siempre con el consentimiento del
 * dueño de los datos (RF-38).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RoadmapServiceImplTest {

    @Mock
    private IRoadmapRepository roadmapRepository;
    @Mock
    private GPTRoadmap gptRoadmap;
    @Mock
    private IEmprendimientosRepository emprendimientosRepository;
    @Mock
    private IEmprendimientosDescripcionRepository descripcionRepository;
    @Mock
    private SecurityUtils securityUtils;

    private RoadmapServiceImpl servicio;
    private Emprendimientos emprendimiento;

    @BeforeEach
    void setUp() {
        servicio = new RoadmapServiceImpl(roadmapRepository, gptRoadmap, emprendimientosRepository, descripcionRepository,
                securityUtils);
        Usuarios dueno = new Usuarios();
        dueno.setId(7);
        emprendimiento = new Emprendimientos();
        emprendimiento.setId(3);
        emprendimiento.setUsuarios(dueno);
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimiento));
        when(descripcionRepository.findByEmprendimientoId(3)).thenReturn(List.of());
        when(roadmapRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void elDuenoGeneraSuRoadmapConSuPropioConsentimiento() {
        sesionDe(7, false);
        when(roadmapRepository.existsByEmprendimiento(emprendimiento)).thenReturn(false);
        when(gptRoadmap.generarRoadmap(eq(7), any(), any())).thenReturn("[]");

        Roadmap roadmap = servicio.save(dto(3));

        assertThat(roadmap.getContenido()).isEqualTo("[]");
        verify(gptRoadmap).generarRoadmap(eq(7), any(), any());
    }

    @Test
    void unAdministradorGeneraConElConsentimientoDelDuenoNoElSuyo() {
        sesionDe(2, true);
        when(roadmapRepository.existsByEmprendimiento(emprendimiento)).thenReturn(false);
        when(gptRoadmap.generarRoadmap(eq(7), any(), any())).thenReturn("[]");

        servicio.save(dto(3));

        verify(gptRoadmap).generarRoadmap(eq(7), any(), any());
    }

    @Test
    void otroEmprendedorRecibe403YNoSeEnviaNadaALaIa() {
        sesionDe(9, false);

        assertThatThrownBy(() -> servicio.save(dto(3))).isInstanceOf(AccesoDenegadoException.class);
        verifyNoInteractions(gptRoadmap);
        verify(roadmapRepository, never()).save(any());
    }

    @Test
    void sinConsentimientoNoSeGuardaNingunRoadmap() {
        sesionDe(7, false);
        when(roadmapRepository.existsByEmprendimiento(emprendimiento)).thenReturn(false);
        when(gptRoadmap.generarRoadmap(eq(7), any(), any())).thenThrow(new ConsentimientoRequeridoException());

        assertThatThrownBy(() -> servicio.save(dto(3))).isInstanceOf(ConsentimientoRequeridoException.class);
        verify(roadmapRepository, never()).save(any());
    }

    @Test
    void siLaDescripcionNoCambioNoSeLlamaALaIa() {
        sesionDe(7, false);
        Roadmap existente = new Roadmap();
        // Sin descripciones, el constructor arma historia y objetivo vacíos: igual a lo guardado
        existente.setHistoria("");
        existente.setObjetivo("");
        when(roadmapRepository.existsByEmprendimiento(emprendimiento)).thenReturn(true);
        when(roadmapRepository.findByEmprendimiento(emprendimiento)).thenReturn(existente);

        servicio.save(dto(3));

        verifyNoInteractions(gptRoadmap);
    }

    @Test
    void unEmprendimientoInexistenteDevuelve404() {
        sesionDe(7, false);
        when(emprendimientosRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.save(dto(99))).isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> servicio.findByIdCompany(99)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void verElRoadmapDeOtroEmprendedorDevuelve403() {
        sesionDe(9, false);

        assertThatThrownBy(() -> servicio.findByIdCompany(3)).isInstanceOf(AccesoDenegadoException.class);
    }

    private void sesionDe(int id, boolean administrador) {
        when(securityUtils.getIdUsuarioAutenticado()).thenReturn(id);
        when(securityUtils.esAdministrador()).thenReturn(administrador);
    }

    private static RoadmapDTO dto(int idEmprendimiento) {
        RoadmapDTO dto = new RoadmapDTO();
        dto.setIdEmprendimiento(idEmprendimiento);
        return dto;
    }
}
