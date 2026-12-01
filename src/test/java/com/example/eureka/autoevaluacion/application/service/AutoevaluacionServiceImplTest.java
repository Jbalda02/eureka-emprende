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

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.example.eureka.autoevaluacion.infrastructure.dto.ResultadoAutoevaluacionDTO;
import com.example.eureka.entrepreneurship.domain.model.OpcionRespuesta;
import com.example.eureka.formulario.domain.model.Pregunta;
import com.example.eureka.formulario.port.out.IOpcionRespuestaRepository;
import com.example.eureka.parametros.port.in.ParametrosService;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;

import static org.assertj.core.api.Assertions.assertThat;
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
    @Mock
    private IOpcionRespuestaRepository opcionRespuestaRepository;
    @Mock
    private ParametrosService parametrosService;

    private AutoevaluacionServiceImpl servicio;

    @BeforeEach
    void setUp() {
        servicio = new AutoevaluacionServiceImpl(repositorio, opcionRespuestaService, valoracionCalculator,
                opcionRespuestaRepository, parametrosService);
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

    // ------------------------------------------------------------------ resultado (RF-08)

    @Test
    void elDuenoObtieneElResultadoConDimensionesYBrechas() {
        Respuesta autoeval = autoevaluacionDe(7);
        Respuesta valoracion = new Respuesta();
        valoracion.setId(24);
        valoracion.setCanalOrigen("QR");
        autoeval.setRespuesta(valoracion);
        when(repositorio.findById(5)).thenReturn(Optional.of(autoeval));
        when(opcionRespuestaRepository.findByRespuestaId(5)).thenReturn(List.of());
        when(opcionRespuestaRepository.findByRespuestaId(24)).thenReturn(List.of(estrellas(1, 1), estrellas(2, 3)));
        when(parametrosService.umbralAutoevaluacion()).thenReturn(new BigDecimal("2.0"));

        ResultadoAutoevaluacionDTO resultado = servicio.obtenerResultado(5, 7, false);

        assertThat(resultado.valoracionOrigen().canalOrigen()).isEqualTo("QR");
        assertThat(resultado.valoracionOrigen().promedio()).isEqualByComparingTo("2.00");
        assertThat(resultado.etapa().codigo()).isEqualTo("EN_DESARROLLO");
        assertThat(resultado.dimensiones()).hasSize(2);
        assertThat(resultado.brechas()).extracting(ResultadoAutoevaluacionDTO.Dimension::idPregunta).containsExactly(1);
    }

    @Test
    void unAdministradorObtieneElResultadoDeCualquierAutoevaluacion() {
        when(repositorio.findById(5)).thenReturn(Optional.of(autoevaluacionDe(7)));
        when(opcionRespuestaRepository.findByRespuestaId(5)).thenReturn(List.of());
        when(parametrosService.umbralAutoevaluacion()).thenReturn(new BigDecimal("2.0"));

        ResultadoAutoevaluacionDTO resultado = servicio.obtenerResultado(5, 2, true);

        assertThat(resultado.valoracionOrigen()).isNull();
        assertThat(resultado.dimensiones()).isEmpty();
    }

    @Test
    void otroEmprendedorNoObtieneElResultado() {
        when(repositorio.findById(5)).thenReturn(Optional.of(autoevaluacionDe(7)));

        assertThatThrownBy(() -> servicio.obtenerResultado(5, 9, false)).isInstanceOf(AccesoDenegadoException.class);
        verify(opcionRespuestaRepository, never()).findByRespuestaId(any());
    }

    @Test
    void elResultadoDeUnaAutoevaluacionInexistenteDa404() {
        when(repositorio.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.obtenerResultado(99, 7, false))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void elIdDeUnaValoracionNoTieneResultadoDeAutoevaluacion() {
        Respuesta valoracion = autoevaluacionDe(7);
        valoracion.setEsAutoEvaluacion(false);
        when(repositorio.findById(5)).thenReturn(Optional.of(valoracion));

        assertThatThrownBy(() -> servicio.obtenerResultado(5, 7, false))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo(CodigoError.SOLICITUD_INVALIDA));
    }

    private static OpcionRespuesta estrellas(long idPregunta, int valor) {
        Pregunta pregunta = new Pregunta();
        pregunta.setIdPregunta(idPregunta);
        pregunta.setPregunta("Criterio " + idPregunta);
        pregunta.setTipo("ESCALA");
        pregunta.setNumeroRespuestas(5);
        OpcionRespuesta respuesta = new OpcionRespuesta();
        respuesta.setPregunta(pregunta);
        respuesta.setValorescala(valor);
        return respuesta;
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
