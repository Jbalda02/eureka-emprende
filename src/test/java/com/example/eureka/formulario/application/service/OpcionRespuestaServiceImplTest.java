package com.example.eureka.formulario.application.service;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.autoevaluacion.domain.model.Respuesta;
import com.example.eureka.autoevaluacion.port.out.IAutoevaluacionRepository;
import com.example.eureka.entrepreneurship.aplication.service.AccesoEmprendimientos;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.domain.model.OpcionRespuesta;
import com.example.eureka.entrepreneurship.port.in.EmprendimientoQrService;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.entrepreneurship.port.out.IPreguntaRepository;
import com.example.eureka.formulario.domain.model.Pregunta;
import com.example.eureka.formulario.infrastructure.dto.response.OpcionRespuestaDTO;
import com.example.eureka.formulario.infrastructure.dto.response.OpcionRespuestaRequestDTO;
import com.example.eureka.formulario.port.out.IOpcionRepository;
import com.example.eureka.formulario.port.out.IOpcionRespuestaRepository;
import com.example.eureka.formulario.port.out.IFormularioRepository;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.util.CustomUserDetails;
import com.example.eureka.solicitudes.port.out.ISolicitudAprobacionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Reglas del guardado de valoraciones y autoevaluaciones (RF-07, RNF-03, RNF-13). El emprendimiento 3
 * es del usuario 7 y está PUBLICADO; el QR resuelve al 3; el 9 es otro emprendedor y el 2, un administrador.
 */
@ExtendWith(MockitoExtension.class)
class OpcionRespuestaServiceImplTest {

    private static final String TOKEN = "3f0c2a8e-5b1d-4c7e-9a2f-6d8e1b4c7a90";
    private static final String SERVICIO = "EVALUACION_SERVICIO";

    @Mock
    private IOpcionRespuestaRepository opcionRespuestaRepository;
    @Mock
    private IEmprendimientosRepository emprendimientosRepository;
    @Mock
    private IOpcionRepository opcionRepository;
    @Mock
    private IPreguntaRepository preguntaRepository;
    @Mock
    private RespuestaManager respuestaManager;
    @Mock
    private EvaluacionEmprendimientoService evaluacionEmprendimientoService;
    @Mock
    private EmprendimientoQrService qrService;
    @Mock
    private IAutoevaluacionRepository respuestaRepository;
    @Mock
    private ISolicitudAprobacionRepository solicitudRepository;

    @Mock
    private IFormularioRepository formularioRepository;
    @Mock
    private LimiteValoracionesPublicas limiteValoraciones;

    private OpcionRespuestaServiceImpl servicio;
    private static final String IP = "203.0.113.7";

    @BeforeEach
    void setUp() {
        servicio = new OpcionRespuestaServiceImpl(opcionRespuestaRepository, emprendimientosRepository,
                opcionRepository, preguntaRepository, respuestaManager, evaluacionEmprendimientoService, qrService,
                new AccesoEmprendimientos(emprendimientosRepository, solicitudRepository), respuestaRepository,
                formularioRepository, limiteValoraciones);
        // Formularios de valoración: pregunta 11 de estrellas (obligatoria) y 12 de estrellas (opcional)
        org.mockito.Mockito.lenient().when(formularioRepository.findByTipoFormularioNombre(any()))
                .thenAnswer(inv -> Optional.of(formulario(inv.getArgument(0))));
        org.mockito.Mockito.lenient().when(limiteValoraciones.permitir(any(), any())).thenReturn(true);
    }

    // ------------------------------------------------------------------ valoración pública

    @Test
    void unaValoracionDesdeElQrDelMismoEmprendimientoSeGuarda() {
        when(qrService.resolverToken(TOKEN)).thenReturn(3);
        prepararGuardado("PUBLICADO");

        List<OpcionRespuestaDTO> guardadas = guardar(List.of(
                respuesta(3, TOKEN, SERVICIO), conPregunta(respuesta(3, TOKEN, SERVICIO), 12)), null);

        assertThat(guardadas).hasSize(2);
        verify(opcionRespuestaRepository, times(2)).save(any(OpcionRespuesta.class));
    }

    @Test
    void unaValoracionSinQrDesdeLaFichaSeGuardaSinSesion() {
        prepararGuardado("PUBLICADO", "Producto");

        assertThat(guardar(List.of(respuesta(3, null, "EVALUACION_PRODUCTO")), null)).hasSize(1);
        verifyNoInteractions(qrService);
    }

    @Test
    void elFormularioDebeCorresponderAlTipoDelEmprendimiento() {
        Emprendimientos producto = emprendimiento("PUBLICADO");
        producto.setTiposEmprendimientos(tipo("Producto"));
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(producto));

        assertSolicitudInvalida(List.of(respuesta(3, null, SERVICIO)), null,
                OpcionRespuestaServiceImpl.MENSAJE_TIPO_NO_CORRESPONDE);
    }

    @Test
    void unStartupSeValoraConElFormularioDeServicio() {
        prepararGuardado("PUBLICADO", "Startup");

        assertThat(guardar(List.of(respuesta(3, null, SERVICIO)), null)).hasSize(1);
    }

    /** Valores límite de la escala de la pregunta (estrellas 1..5 y recomendación 1..10) */
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"5, 0, false", "5, 1, true", "5, 5, true", "5, 6, false",
            "10, 0, false", "10, 1, true", "10, 10, true", "10, 11, false"})
    void laCalificacionDebeEstarEnLaEscalaDeLaPregunta(int escala, int valor, boolean valida) {
        Pregunta pregunta = new Pregunta();
        pregunta.setIdPregunta(11L);
        pregunta.setTipo("ESCALA");
        pregunta.setNumeroRespuestas(escala);
        if (valida) {
            org.assertj.core.api.Assertions.assertThatCode(
                    () -> OpcionRespuestaServiceImpl.validarEscala(pregunta, valor)).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(() -> OpcionRespuestaServiceImpl.validarEscala(pregunta, valor))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getCodigo()).isEqualTo(CodigoError.DATOS_INVALIDOS));
        }
    }

    @Test
    void unaCalificacionFueraDeEscalaNoGuardaNada() {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimiento("PUBLICADO")));
        Pregunta estrellas = new Pregunta();
        estrellas.setIdPregunta(11L);
        estrellas.setTipo("ESCALA");
        estrellas.setNumeroRespuestas(5);
        when(preguntaRepository.findById(11L)).thenReturn(Optional.of(estrellas));
        OpcionRespuestaRequestDTO seis = respuesta(3, null, SERVICIO);
        seis.setValorescala(6);

        assertThatThrownBy(() -> guardar(List.of(seis), null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo(CodigoError.DATOS_INVALIDOS));
        verify(opcionRespuestaRepository, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"EN_REVISION", "BORRADOR", "PENDIENTE_APROBACION", "RECHAZADO"})
    void sinQrNoSeValoraUnEmprendimientoNoPublicado(String estado) {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimiento(estado)));

        assertThatThrownBy(() -> guardar(List.of(respuesta(3, null, SERVICIO)), null))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verifyNoInteractions(opcionRespuestaRepository);
    }

    @Test
    void noSeMezclanEmprendimientosEnUnaValoracion() {
        assertSolicitudInvalida(List.of(respuesta(3, null, SERVICIO), respuesta(8, null, SERVICIO)), null,
                OpcionRespuestaServiceImpl.MENSAJE_MISMO_EMPRENDIMIENTO);
    }

    @Test
    void noSeMezclanFormulariosEnUnaValoracion() {
        assertSolicitudInvalida(List.of(respuesta(3, null, SERVICIO), respuesta(3, null, "EVALUACION_PRODUCTO")),
                null, OpcionRespuestaServiceImpl.MENSAJE_MISMO_FORMULARIO);
    }

    @Test
    void unTipoDeFormularioDesconocidoSeRechaza() {
        assertSolicitudInvalida(List.of(respuesta(3, null, "OTRO")), null, OpcionRespuestaServiceImpl.MENSAJE_TIPO_INVALIDO);
    }

    @Test
    void unTokenDeOtroEmprendimientoSeRechaza() {
        when(qrService.resolverToken(TOKEN)).thenReturn(3);

        assertSolicitudInvalida(List.of(respuesta(5, TOKEN, SERVICIO)), null,
                OpcionRespuestaServiceImpl.MENSAJE_INCOMPATIBLE_QR);
    }

    @Test
    void laAutoevaluacionNoSePuedeEnviarDesdeElQr() {
        assertSolicitudInvalida(List.of(respuesta(3, TOKEN, "AUTOEVALUACION")), sesion(7, "EMPRENDEDOR"),
                OpcionRespuestaServiceImpl.MENSAJE_INCOMPATIBLE_QR);
    }

    @Test
    void noSeMezclanRespuestasConYSinToken() {
        assertSolicitudInvalida(List.of(respuesta(3, null, SERVICIO), respuesta(3, TOKEN, SERVICIO)), null,
                OpcionRespuestaServiceImpl.MENSAJE_INCOMPATIBLE_QR);
        verifyNoInteractions(qrService);
    }

    @Test
    void unQrNoDisponibleImpideGuardar() {
        when(qrService.resolverToken(TOKEN)).thenThrow(new BusinessException(HttpStatus.GONE,
                CodigoError.QR_NO_DISPONIBLE, "Este código QR ya no está disponible"));

        assertThatThrownBy(() -> guardar(List.of(respuesta(3, TOKEN, SERVICIO)), null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.GONE));
        verifyNoInteractions(opcionRespuestaRepository);
    }

    @Test
    void unaValoracionVaciaDa400DatosInvalidos() {
        assertThatThrownBy(() -> guardar(List.of(), null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo(CodigoError.DATOS_INVALIDOS));
        assertThatThrownBy(() -> guardar(null, null)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(opcionRespuestaRepository);
    }

    @Test
    void unEmprendimientoInexistenteDa404EnLugarDe500() {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> guardar(List.of(respuesta(3, null, SERVICIO)), null))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ------------------------------------------------------------------ cabeceras y autoevaluación

    @Test
    void sinSesionNoSeAnexanRespuestasAUnaCabeceraExistente() {
        OpcionRespuestaRequestDTO anexa = respuesta(3, null, SERVICIO);
        anexa.setIdRespuesta(1);

        assertThatThrownBy(() -> guardar(List.of(anexa), null)).isInstanceOf(NoAutenticadoException.class);
        verifyNoInteractions(opcionRespuestaRepository, respuestaRepository);
    }

    @Test
    void sinSesionNoSeCreaUnaAutoevaluacion() {
        assertThatThrownBy(() -> guardar(List.of(autoevaluacion(3, 40)), null))
                .isInstanceOf(NoAutenticadoException.class);
        verifyNoInteractions(opcionRespuestaRepository);
    }

    @Test
    void otroEmprendedorNoCreaUnaAutoevaluacionAjena() {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimiento("PUBLICADO")));

        assertThatThrownBy(() -> guardar(List.of(autoevaluacion(3, 40)), sesion(9, "EMPRENDEDOR")))
                .isInstanceOf(AccesoDenegadoException.class);
        verifyNoInteractions(opcionRespuestaRepository, respuestaRepository);
    }

    @Test
    void elDuenoGuardaSuAutoevaluacionEnlazadaASuValoracion() {
        prepararGuardado("PUBLICADO");
        when(respuestaRepository.findById(40)).thenReturn(Optional.of(cabecera(3, false)));

        assertThat(guardar(List.of(autoevaluacion(3, 40)), sesion(7, "EMPRENDEDOR"))).hasSize(1);
    }

    @Test
    void unAdministradorPuedeGuardarLaAutoevaluacionDeUnEmprendimientoNoPublicado() {
        prepararGuardado("EN_REVISION");
        when(respuestaRepository.findById(40)).thenReturn(Optional.of(cabecera(3, false)));

        assertThat(guardar(List.of(autoevaluacion(3, 40)), sesion(2, "ADMINISTRADOR"))).hasSize(1);
    }

    @Test
    void elDuenoNoEnlazaSuAutoevaluacionALaValoracionDeOtroEmprendimiento() {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimiento("PUBLICADO")));
        when(respuestaRepository.findById(40)).thenReturn(Optional.of(cabecera(8, false)));

        assertSolicitudInvalida(List.of(autoevaluacion(3, 40)), sesion(7, "EMPRENDEDOR"),
                OpcionRespuestaServiceImpl.MENSAJE_ORIGEN_INVALIDO);
    }

    @Test
    void elOrigenDeUnaAutoevaluacionNoPuedeSerOtraAutoevaluacion() {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimiento("PUBLICADO")));
        when(respuestaRepository.findById(40)).thenReturn(Optional.of(cabecera(3, true)));

        assertSolicitudInvalida(List.of(autoevaluacion(3, 40)), sesion(7, "EMPRENDEDOR"),
                OpcionRespuestaServiceImpl.MENSAJE_ORIGEN_INVALIDO);
    }

    @Test
    void elDuenoNoAnexaRespuestasALaCabeceraDeOtroEmprendimiento() {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimiento("PUBLICADO")));
        when(respuestaRepository.findById(1)).thenReturn(Optional.of(cabecera(8, false)));
        OpcionRespuestaRequestDTO anexa = respuesta(3, null, SERVICIO);
        anexa.setIdRespuesta(1);

        assertSolicitudInvalida(List.of(anexa), sesion(7, "EMPRENDEDOR"),
                OpcionRespuestaServiceImpl.MENSAJE_CABECERA_AJENA);
    }

    @Test
    void unaCabeceraInexistenteDa404() {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimiento("PUBLICADO")));
        when(respuestaRepository.findById(40)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> guardar(List.of(autoevaluacion(3, 40)), sesion(7, "EMPRENDEDOR")))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ------------------------------------------------------------------ utilidades

    // ------------------------------------------------------------------ preguntas del formulario y límite

    @Test
    void unaSolaPreguntaQueNoEsLaObligatoriaSeRechaza() {

        assertDatosInvalidos(List.of(conPregunta(respuesta(3, null, SERVICIO), 12)),
                "Falta la pregunta 11, que es obligatoria");
    }

    @Test
    void unaPreguntaRepetidaSeRechaza() {
        List<OpcionRespuestaRequestDTO> diez = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            diez.add(respuesta(3, TOKEN, SERVICIO));
        }

        assertDatosInvalidos(diez, "La pregunta 11 está repetida");
        verifyNoInteractions(qrService);
    }

    @Test
    void unaPreguntaDeOtroFormularioSeRechaza() {

        assertDatosInvalidos(List.of(respuesta(3, null, SERVICIO), conPregunta(respuesta(3, null, SERVICIO), 99)),
                "La pregunta 99 no pertenece al formulario EVALUACION_SERVICIO");
    }

    @Test
    void unaObligatoriaSinCalificacionSeRechaza() {
        OpcionRespuestaRequestDTO vacia = respuesta(3, null, SERVICIO);
        vacia.setValorescala(null);

        assertDatosInvalidos(List.of(vacia), "La pregunta 11 es obligatoria");
    }

    @Test
    void laPreguntaOpcionalSePuedeOmitirOEnviarSinValor() {
        prepararGuardado("PUBLICADO");
        OpcionRespuestaRequestDTO opcionalSinValor = conPregunta(respuesta(3, null, SERVICIO), 12);
        opcionalSinValor.setValorescala(null);

        assertThat(guardar(List.of(respuesta(3, null, SERVICIO), opcionalSinValor), null)).hasSize(2);
    }

    @Test
    void alSuperarElLimiteDa429SinGuardar() {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimiento("PUBLICADO")));
        when(limiteValoraciones.permitir(IP, 3)).thenReturn(false);

        assertThatThrownBy(() -> guardar(List.of(respuesta(3, null, SERVICIO)), null))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(429);
                    assertThat(e.getCodigo()).isEqualTo(CodigoError.DEMASIADAS_SOLICITUDES);
                });
        verify(opcionRespuestaRepository, never()).save(any());
    }

    @Test
    void laAutoevaluacionDelDuenoNoCuentaParaElLimite() {
        prepararGuardado("PUBLICADO");
        when(respuestaRepository.findById(40)).thenReturn(Optional.of(cabecera(3, false)));

        guardar(List.of(autoevaluacion(3, 40)), sesion(7, "EMPRENDEDOR"));

        verify(limiteValoraciones, never()).permitir(any(), any());
    }

    private void assertDatosInvalidos(List<OpcionRespuestaRequestDTO> respuestas, String mensaje) {
        assertThatThrownBy(() -> guardar(respuestas, null))
                .isInstanceOfSatisfying(com.example.eureka.shared.exception.DatosInvalidosException.class, e -> {
                    assertThat(e.getCodigo()).isEqualTo(CodigoError.DATOS_INVALIDOS);
                    assertThat(e.getErrores()).extracting(er -> er.mensaje()).contains(mensaje);
                });
        verify(opcionRespuestaRepository, never()).save(any());
        verify(limiteValoraciones, never()).permitir(any(), any());
    }

    private List<OpcionRespuestaDTO> guardar(List<OpcionRespuestaRequestDTO> respuestas, CustomUserDetails usuario) {
        return servicio.save(respuestas, usuario, IP);
    }

    private static OpcionRespuestaRequestDTO conPregunta(OpcionRespuestaRequestDTO dto, int idPregunta) {
        dto.setIdsPregunta(idPregunta);
        return dto;
    }

    private static com.example.eureka.formulario.domain.model.Formulario formulario(String tipo) {
        com.example.eureka.formulario.domain.model.Formulario formulario =
                new com.example.eureka.formulario.domain.model.Formulario();
        formulario.getFormularioPreguntas().add(enFormulario(formulario, 11, 1, true));
        formulario.getFormularioPreguntas().add(enFormulario(formulario, 12, 2, false));
        return formulario;
    }

    private static com.example.eureka.formulario.domain.model.FormularioPregunta enFormulario(
            com.example.eureka.formulario.domain.model.Formulario formulario, long idPregunta, int orden,
            boolean obligatoria) {
        Pregunta pregunta = new Pregunta();
        pregunta.setIdPregunta(idPregunta);
        pregunta.setTipo("ESCALA");
        pregunta.setNumeroRespuestas(5);
        com.example.eureka.formulario.domain.model.FormularioPregunta fp =
                new com.example.eureka.formulario.domain.model.FormularioPregunta();
        fp.setFormulario(formulario);
        fp.setPregunta(pregunta);
        fp.setOrden(orden);
        fp.setObligatoria(obligatoria);
        return fp;
    }

    private void assertSolicitudInvalida(List<OpcionRespuestaRequestDTO> respuestas, CustomUserDetails usuario,
                                         String mensaje) {
        assertThatThrownBy(() -> guardar(respuestas, usuario))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getCodigo()).isEqualTo(CodigoError.SOLICITUD_INVALIDA);
                    assertThat(e.getMessage()).isEqualTo(mensaje);
                });
        verify(opcionRespuestaRepository, never()).save(any());
        verify(respuestaManager, never()).obtenerRespuestaCabecera(any(), any(), any(), any());
    }

    private void prepararGuardado(String estado) {
        prepararGuardado(estado, null);
    }

    private void prepararGuardado(String estado, String subTipo) {
        Pregunta pregunta = new Pregunta();
        pregunta.setIdPregunta(11L);
        Respuesta cabecera = new Respuesta();
        cabecera.setId(40);
        Emprendimientos emprendimiento = emprendimiento(estado);
        if (subTipo != null) {
            emprendimiento.setTiposEmprendimientos(tipo(subTipo));
        }
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimiento));
        org.mockito.Mockito.lenient().when(preguntaRepository.findById(11L)).thenReturn(Optional.of(pregunta));
        Pregunta opcional = new Pregunta();
        opcional.setIdPregunta(12L);
        org.mockito.Mockito.lenient().when(preguntaRepository.findById(12L)).thenReturn(Optional.of(opcional));
        when(respuestaManager.obtenerRespuestaCabecera(any(), any(), any(), any()))
                .thenReturn(new RespuestaManager.ResultadoCabeceras(cabecera, cabecera, null));
        when(opcionRespuestaRepository.save(any(OpcionRespuesta.class))).thenAnswer(inv -> {
            OpcionRespuesta guardada = inv.getArgument(0);
            guardada.setId(100);
            return guardada;
        });
    }

    private static com.example.eureka.general.domain.model.TiposEmprendimientos tipo(String subTipo) {
        com.example.eureka.general.domain.model.TiposEmprendimientos tipo =
                new com.example.eureka.general.domain.model.TiposEmprendimientos();
        tipo.setSubTipo(subTipo);
        return tipo;
    }

    private static Emprendimientos emprendimiento(String estado) {
        Usuarios dueno = new Usuarios();
        dueno.setId(7);
        Emprendimientos emprendimiento = new Emprendimientos();
        emprendimiento.setId(3);
        emprendimiento.setUsuarios(dueno);
        emprendimiento.setEstadoEmprendimiento(estado);
        return emprendimiento;
    }

    private static Respuesta cabecera(int idEmprendimiento, boolean esAutoevaluacion) {
        Emprendimientos emprendimiento = new Emprendimientos();
        emprendimiento.setId(idEmprendimiento);
        Respuesta respuesta = new Respuesta();
        respuesta.setId(40);
        respuesta.setEmprendimientos(emprendimiento);
        respuesta.setEsAutoEvaluacion(esAutoevaluacion);
        return respuesta;
    }

    private static CustomUserDetails sesion(int id, String rol) {
        Usuarios usuario = new Usuarios();
        usuario.setId(id);
        return new CustomUserDetails(usuario, List.of(new SimpleGrantedAuthority("ROLE_" + rol)));
    }

    /** Como la envía hoy el frontend (autoevaluacion.component.ts) */
    private static OpcionRespuestaRequestDTO autoevaluacion(int idEmprendimiento, Integer idValoracionOrigen) {
        OpcionRespuestaRequestDTO dto = respuesta(idEmprendimiento, null, "AUTOEVALUACION");
        dto.setIdRespuestaValoracion(idValoracionOrigen);
        return dto;
    }

    private static OpcionRespuestaRequestDTO respuesta(int idEmprendimiento, String token, String tipo) {
        OpcionRespuestaRequestDTO dto = new OpcionRespuestaRequestDTO();
        dto.setIdEmprendimiento(idEmprendimiento);
        dto.setIdsPregunta(11);
        dto.setIdsOpciones(new ArrayList<>());
        dto.setValorescala(5);
        dto.setTipoFormulario(tipo);
        dto.setTokenQr(token);
        return dto;
    }
}
