package com.example.eureka.autoevaluacion.application.service;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.autoevaluacion.domain.model.Respuesta;
import com.example.eureka.autoevaluacion.domain.service.ValoracionCalculator;
import com.example.eureka.autoevaluacion.port.out.IAutoevaluacionRepository;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.formulario.port.in.OpcionRespuestaService;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** RNF-03: el detalle de una autoevaluación es del dueño del emprendimiento evaluado o del administrador */
@ExtendWith(MockitoExtension.class)
class AutoevaluacionServiceImplTest {

    private static final Pageable PAGINA = PageRequest.of(0, 10);

    @Mock
    private IAutoevaluacionRepository repositorio;
    @Mock
    private OpcionRespuestaService opcionRespuestaService;
    @Mock
    private ValoracionCalculator valoracionCalculator;

    private AutoevaluacionServiceImpl servicio;

    @BeforeEach
    void setUp() {
        servicio = new AutoevaluacionServiceImpl(repositorio, opcionRespuestaService, valoracionCalculator);
    }

    @Test
    void elDuenoVeElDetalleDeSuAutoevaluacion() {
        when(repositorio.findById(5)).thenReturn(Optional.of(autoevaluacionDe(7)));
        when(opcionRespuestaService.findAllByRespuesta(any(), any())).thenReturn(Page.empty());

        assertThatCode(() -> servicio.obtenerDetalleAutoevaluacion(5L, 7, false, PAGINA)).doesNotThrowAnyException();
    }

    @Test
    void unAdministradorVeCualquierDetalle() {
        when(repositorio.findById(5)).thenReturn(Optional.of(autoevaluacionDe(7)));
        when(opcionRespuestaService.findAllByRespuesta(any(), any())).thenReturn(Page.empty());

        assertThatCode(() -> servicio.obtenerDetalleAutoevaluacion(5L, 2, true, PAGINA)).doesNotThrowAnyException();
    }

    @Test
    void otroEmprendedorRecibe403YNoSeLeenLasRespuestas() {
        when(repositorio.findById(5)).thenReturn(Optional.of(autoevaluacionDe(7)));

        assertThatThrownBy(() -> servicio.obtenerDetalleAutoevaluacion(5L, 9, false, PAGINA))
                .isInstanceOf(AccesoDenegadoException.class);
        verify(opcionRespuestaService, never()).findAllByRespuesta(any(), any());
    }

    @Test
    void unaAutoevaluacionInexistenteDevuelve404() {
        when(repositorio.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.obtenerDetalleAutoevaluacion(99L, 7, false, PAGINA))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void elListadoDelEmprendedorFiltraPorSusEmprendimientos() {
        when(repositorio.findAllByEsAutoEvaluacionTrueAndEmprendimientos_Usuarios_Id(7, PAGINA)).thenReturn(Page.empty());

        servicio.listarAutoevaluacionesDeUsuario(7, PAGINA);

        verify(repositorio).findAllByEsAutoEvaluacionTrueAndEmprendimientos_Usuarios_Id(7, PAGINA);
        verify(repositorio, never()).findAllByEsAutoEvaluacionTrue(any());
    }

    private static Respuesta autoevaluacionDe(int idDueno) {
        Usuarios dueno = new Usuarios();
        dueno.setId(idDueno);
        Emprendimientos emprendimiento = new Emprendimientos();
        emprendimiento.setId(3);
        emprendimiento.setUsuarios(dueno);
        Respuesta respuesta = new Respuesta();
        respuesta.setId(5);
        respuesta.setEsAutoEvaluacion(true);
        respuesta.setEmprendimientos(emprendimiento);
        return respuesta;
    }
}
