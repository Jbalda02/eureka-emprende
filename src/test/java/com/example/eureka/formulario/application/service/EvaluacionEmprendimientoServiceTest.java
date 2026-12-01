package com.example.eureka.formulario.application.service;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.autoevaluacion.domain.model.Respuesta;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.domain.model.OpcionRespuesta;
import com.example.eureka.formulario.domain.model.Pregunta;
import com.example.eureka.formulario.infrastructure.dto.response.OpcionRespuestaRequestDTO;
import com.example.eureka.metricas.port.in.MetricasPreguntaService;
import com.example.eureka.notificacion.port.in.NotificacionService;
import com.example.eureka.parametros.port.in.ParametrosService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Disparo de la solicitud de autoevaluación (RF-10, RF-11b, T4.5). El emprendimiento 3 es del usuario 7 */
@ExtendWith(MockitoExtension.class)
class EvaluacionEmprendimientoServiceTest {

    @Mock
    private MetricasPreguntaService metricasPreguntaService;
    @Mock
    private NotificacionService notificacionService;
    @Mock
    private ParametrosService parametrosService;

    private EvaluacionEmprendimientoService servicio;

    @BeforeEach
    void setUp() {
        servicio = new EvaluacionEmprendimientoService(metricasPreguntaService, notificacionService, parametrosService);
    }

    @Test
    void unPromedioBajoElUmbralNotificaEnlazadoALaValoracion() {
        when(parametrosService.umbralAutoevaluacion()).thenReturn(new BigDecimal("2.0"));

        servicio.procesarEvaluacion(emprendimiento(), estrellas(1, 2, 2), valoracion("QR"), pedido("EVALUACION_SERVICIO"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> metadata = ArgumentCaptor.forClass(Map.class);
        verify(notificacionService).crearSolicitudAutoevaluacion(eq(7), anyString(), anyString(), eq(24), eq(3),
                metadata.capture());
        assertThat(metadata.getValue()).containsEntry("idValoracion", 24).containsEntry("canalOrigen", "QR");
        assertThat((BigDecimal) metadata.getValue().get("promedio")).isEqualByComparingTo("1.67");
        assertThat((BigDecimal) metadata.getValue().get("umbral")).isEqualByComparingTo("2.0");
        verify(metricasPreguntaService).procesarValoracionPorPreguntas(any(), any());
    }

    /** Valores límite con el umbral por defecto 2.0: igual al umbral no notifica (antes, con <= 2, sí) */
    @ParameterizedTest(name = "valores={0} umbral={1} notifica={2}")
    @CsvSource({
            "'2,2,2', 2.0, false",
            "'1,2,2', 2.0, true",
            "'2,2,3', 2.0, false",
            "'1,1,1', 1.0, false",
            "'1,1,1', 1.1, true",
            "'5,5,5', 5.0, false",
            "'4,5,5', 5.0, true",
            "'3,3,3', 3.0, false",
            "'2,3,3', 3.0, true"
    })
    void valoresLimiteDelDisparo(String valores, String umbral, boolean notifica) {
        when(parametrosService.umbralAutoevaluacion()).thenReturn(new BigDecimal(umbral));
        int[] v = java.util.Arrays.stream(valores.split(",")).mapToInt(Integer::parseInt).toArray();

        servicio.procesarEvaluacion(emprendimiento(), estrellas(v), valoracion("ENLACE"), pedido("EVALUACION_PRODUCTO"));

        verify(notificacionService, notifica ? org.mockito.Mockito.times(1) : never())
                .crearSolicitudAutoevaluacion(anyInt(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void laPreguntaDeRecomendacionNoEntraEnElPromedio() {
        when(parametrosService.umbralAutoevaluacion()).thenReturn(new BigDecimal("2.0"));
        List<OpcionRespuesta> respuestas = new ArrayList<>(estrellas(1, 1));
        respuestas.add(respuesta(4, 10, 10));   // con la escala de 10 el promedio daría 4.0

        servicio.procesarEvaluacion(emprendimiento(), respuestas, valoracion("QR"), pedido("EVALUACION_SERVICIO"));

        verify(notificacionService).crearSolicitudAutoevaluacion(anyInt(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void sinRespuestasDeEstrellasNoHayPromedioNiNotificacion() {
        servicio.procesarEvaluacion(emprendimiento(), List.of(respuesta(4, 10, 2)), valoracion("QR"),
                pedido("EVALUACION_SERVICIO"));

        verifyNoInteractions(notificacionService, parametrosService);
    }

    @Test
    void unaAutoevaluacionNoDisparaNada() {
        servicio.procesarEvaluacion(emprendimiento(), estrellas(1), valoracion(null), pedido("AUTOEVALUACION"));

        verifyNoInteractions(notificacionService, metricasPreguntaService, parametrosService);
    }

    @Test
    void sinCabeceraDeValoracionNoSeHaceNada() {
        servicio.procesarEvaluacion(emprendimiento(), estrellas(1), null, pedido("EVALUACION_SERVICIO"));

        verifyNoInteractions(notificacionService, metricasPreguntaService);
    }

    private static List<OpcionRespuestaRequestDTO> pedido(String tipo) {
        OpcionRespuestaRequestDTO dto = new OpcionRespuestaRequestDTO();
        dto.setTipoFormulario(tipo);
        return List.of(dto);
    }

    private static Respuesta valoracion(String canal) {
        Respuesta r = new Respuesta();
        r.setId(24);
        r.setEsAutoEvaluacion(false);
        r.setCanalOrigen(canal);
        return r;
    }

    private static Emprendimientos emprendimiento() {
        Usuarios dueno = new Usuarios();
        dueno.setId(7);
        Emprendimientos e = new Emprendimientos();
        e.setId(3);
        e.setNombreComercial("Café");
        e.setUsuarios(dueno);
        return e;
    }

    private static List<OpcionRespuesta> estrellas(int... valores) {
        List<OpcionRespuesta> lista = new ArrayList<>();
        for (int i = 0; i < valores.length; i++) {
            lista.add(respuesta(i + 1, 5, valores[i]));
        }
        return lista;
    }

    private static OpcionRespuesta respuesta(long idPregunta, int escala, int valor) {
        Pregunta p = new Pregunta();
        p.setIdPregunta(idPregunta);
        p.setTipo("ESCALA");
        p.setNumeroRespuestas(escala);
        OpcionRespuesta r = new OpcionRespuesta();
        r.setPregunta(p);
        r.setValorescala(valor);
        return r;
    }
}
