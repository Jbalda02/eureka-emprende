package com.example.eureka.perfil.application.service;

import com.example.eureka.perfil.domain.model.EtapaEmprendimiento;
import com.example.eureka.perfil.domain.model.SectorEmprendimiento;
import com.example.eureka.perfil.domain.model.TipoCatalogo;
import com.example.eureka.perfil.infrastructure.dto.request.CatalogoRequestDTO;
import com.example.eureka.perfil.infrastructure.dto.response.ElementoCatalogoDTO;
import com.example.eureka.perfil.port.out.IEtapaEmprendimientoRepository;
import com.example.eureka.perfil.port.out.IObjetivoEmprendimientoRepository;
import com.example.eureka.perfil.port.out.IPerfilEmprendedorRepository;
import com.example.eureka.perfil.port.out.ISectorEmprendimientoRepository;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** CRUD de los catálogos del perfil de emprendedor (RF-02) */
@ExtendWith(MockitoExtension.class)
class CatalogoPerfilServiceImplTest {

    @Mock
    private ISectorEmprendimientoRepository sectores;
    @Mock
    private IEtapaEmprendimientoRepository etapas;
    @Mock
    private IObjetivoEmprendimientoRepository objetivos;
    @Mock
    private IPerfilEmprendedorRepository perfiles;

    private CatalogoPerfilServiceImpl servicio;

    @BeforeEach
    void setUp() {
        servicio = new CatalogoPerfilServiceImpl(sectores, etapas, objetivos, perfiles);
    }

    @Test
    void listarSinInactivosUsaLaConsultaDeActivos() {
        when(etapas.findAllByActivoTrueOrderByOrdenAscNombreAsc()).thenReturn(List.of(etapa(1, "Idea", true)));

        List<ElementoCatalogoDTO> lista = servicio.listar(TipoCatalogo.ETAPAS, false);

        assertThat(lista).extracting(ElementoCatalogoDTO::getNombre).containsExactly("Idea");
        verify(etapas, never()).findAllByOrderByOrdenAscNombreAsc();
    }

    @Test
    void crearRecortaElNombreYPoneValoresPorDefecto() {
        when(sectores.existsByNombreIgnoreCase("Economía circular")).thenReturn(false);
        when(sectores.saveAndFlush(any())).thenAnswer(inv -> {
            SectorEmprendimiento s = inv.getArgument(0);
            s.setId(20);
            return s;
        });

        ElementoCatalogoDTO creado = servicio.crear(TipoCatalogo.SECTORES,
                new CatalogoRequestDTO("  Economía circular ", "  ", null, null));

        assertThat(creado.getId()).isEqualTo(20);
        assertThat(creado.getNombre()).isEqualTo("Economía circular");
        assertThat(creado.getDescripcion()).isNull();
        assertThat(creado.getOrden()).isZero();
        assertThat(creado.getActivo()).isTrue();
    }

    @Test
    void crearUnNombreRepetidoDevuelve409() {
        when(sectores.existsByNombreIgnoreCase("tecnología y software")).thenReturn(true);

        assertThatThrownBy(() -> servicio.crear(TipoCatalogo.SECTORES,
                new CatalogoRequestDTO("tecnología y software", null, 1, true)))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(409);
                    assertThat(e.getCodigo()).isEqualTo("CONFLICTO");
                    assertThat(e.getMessage()).isEqualTo("Ya existe un sector con el nombre \"tecnología y software\"");
                });
        verify(sectores, never()).saveAndFlush(any());
    }

    @Test
    void siElIndiceUnicoFallaPorConcurrenciaTambienDevuelve409() {
        when(sectores.existsByNombreIgnoreCase("Nuevo")).thenReturn(false);
        when(sectores.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq"));

        assertThatThrownBy(() -> servicio.crear(TipoCatalogo.SECTORES, new CatalogoRequestDTO("Nuevo", null, 1, true)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus().value()).isEqualTo(409));
    }

    @Test
    void actualizarPermiteDesactivar() {
        EtapaEmprendimiento idea = etapa(1, "Idea", true);
        when(etapas.findById(1)).thenReturn(Optional.of(idea));
        when(etapas.existsByNombreIgnoreCaseAndIdNot("Idea", 1)).thenReturn(false);
        when(etapas.saveAndFlush(idea)).thenReturn(idea);

        ElementoCatalogoDTO dto = servicio.actualizar(TipoCatalogo.ETAPAS, 1, new CatalogoRequestDTO("Idea", "x", 1, false));

        assertThat(dto.getActivo()).isFalse();
    }

    @Test
    void actualizarUnoInexistenteDevuelve404() {
        when(etapas.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.actualizar(TipoCatalogo.ETAPAS, 99, new CatalogoRequestDTO("X", null, 1, true)))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("No existe la etapa con id 99");
    }

    @Test
    void eliminarUnValorQueUsanPerfilesDevuelve409() {
        when(etapas.findById(1)).thenReturn(Optional.of(etapa(1, "Idea", true)));
        when(perfiles.countByEtapa_Id(1)).thenReturn(3L);

        assertThatThrownBy(() -> servicio.eliminar(TipoCatalogo.ETAPAS, 1))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(409);
                    assertThat(e.getMessage())
                            .isEqualTo("No se puede eliminar la etapa \"Idea\" porque la usan 3 perfiles. Desactívala en su lugar");
                });
        verify(etapas, never()).delete(any());
    }

    @Test
    void eliminarUnValorSinUsoLoBorra() {
        EtapaEmprendimiento idea = etapa(1, "Idea", true);
        when(etapas.findById(1)).thenReturn(Optional.of(idea));
        when(perfiles.countByEtapa_Id(1)).thenReturn(0L);

        servicio.eliminar(TipoCatalogo.ETAPAS, 1);

        ArgumentCaptor<EtapaEmprendimiento> borrado = ArgumentCaptor.forClass(EtapaEmprendimiento.class);
        verify(etapas).delete(borrado.capture());
        assertThat(borrado.getValue()).isSameAs(idea);
    }

    @Test
    void unTipoDeCatalogoDesconocidoDevuelve404() {
        assertThatThrownBy(() -> TipoCatalogo.desdeRuta("paises"))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("El catálogo 'paises' no existe");
        assertThat(TipoCatalogo.desdeRuta("Sectores")).isEqualTo(TipoCatalogo.SECTORES);
    }

    private static EtapaEmprendimiento etapa(int id, String nombre, boolean activo) {
        EtapaEmprendimiento etapa = new EtapaEmprendimiento();
        etapa.setId(id);
        etapa.setNombre(nombre);
        etapa.setActivo(activo);
        etapa.setOrden(id);
        return etapa;
    }
}
