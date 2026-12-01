package com.example.eureka.formulario.application.service;

import com.example.eureka.autoevaluacion.port.out.IAutoevaluacionRepository;
import com.example.eureka.entrepreneurship.aplication.service.AccesoEmprendimientos;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.domain.model.TipoFormularioValoracion;
import com.example.eureka.entrepreneurship.port.in.EmprendimientoQrService;
import com.example.eureka.entrepreneurship.domain.model.OpcionRespuesta;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.entrepreneurship.port.out.IPreguntaRepository;
import com.example.eureka.formulario.domain.model.Opciones;
import com.example.eureka.autoevaluacion.domain.model.Respuesta;
import com.example.eureka.formulario.domain.model.Pregunta;
import com.example.eureka.formulario.infrastructure.dto.response.OpcionResponseDTO;
import com.example.eureka.formulario.infrastructure.dto.response.OpcionRespuestaDTO;
import com.example.eureka.formulario.infrastructure.dto.response.OpcionRespuestaRequestDTO;
import com.example.eureka.formulario.port.in.OpcionRespuestaService;
import com.example.eureka.formulario.port.out.IOpcionRepository;
import com.example.eureka.formulario.port.out.IOpcionRespuestaRepository;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.RespuestaError;
import com.example.eureka.formulario.domain.model.Formulario;
import com.example.eureka.formulario.domain.model.FormularioPregunta;
import com.example.eureka.formulario.port.out.IFormularioRepository;
import org.springframework.http.HttpStatus;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import com.example.eureka.shared.exception.DatosInvalidosException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.enums.EstadoEmprendimiento;
import com.example.eureka.shared.logging.RegistroOperacion;
import com.example.eureka.shared.util.CustomUserDetails;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Slf4j
@Service
@Transactional(readOnly = true)
public class OpcionRespuestaServiceImpl implements OpcionRespuestaService {

    private final IOpcionRespuestaRepository opcionRespuestaRepository;
    private final IEmprendimientosRepository emprendimientosRepository;
    private final IOpcionRepository opcionRepository;
    private final IPreguntaRepository preguntaRepository;
    private final RespuestaManager respuestaManager; // NUEVO
    private final EvaluacionEmprendimientoService evaluacionEmprendimientoService;
    private final EmprendimientoQrService qrService;
    private final AccesoEmprendimientos accesoEmprendimientos;
    private final IAutoevaluacionRepository respuestaRepository;
    private final IFormularioRepository formularioRepository;
    private final LimiteValoracionesPublicas limiteValoraciones;

    /** Formularios que un visitante (sin sesión, con o sin QR) puede responder: las valoraciones */
    static final Set<String> TIPOS_VALORACION = Set.of("EVALUACION_SERVICIO", "EVALUACION_PRODUCTO");
    static final String TIPO_AUTOEVALUACION = "AUTOEVALUACION";
    static final String MENSAJE_INCOMPATIBLE_QR = "Las respuestas no corresponden al código QR escaneado";
    static final String MENSAJE_MISMO_EMPRENDIMIENTO = "Todas las respuestas deben ser del mismo emprendimiento";
    static final String MENSAJE_MISMO_FORMULARIO = "Todas las respuestas deben ser del mismo formulario";
    static final String MENSAJE_TIPO_INVALIDO = "El tipo de formulario no es válido";
    static final String MENSAJE_TIPO_NO_CORRESPONDE = "El formulario no corresponde al tipo del emprendimiento";
    static final String TIPO_PREGUNTA_ESCALA = "ESCALA";
    static final String MENSAJE_CABECERA_AJENA = "La respuesta indicada no pertenece a este emprendimiento";
    static final String MENSAJE_ORIGEN_INVALIDO = "La valoración de origen no es válida";
    static final String MENSAJE_DEMASIADAS = "Se recibieron demasiadas valoraciones en poco tiempo. Intenta nuevamente en unos minutos.";
    private static final String MODULO = "formularios";

    public OpcionRespuestaServiceImpl(IOpcionRespuestaRepository opcionRespuestaRepository,
                                      IEmprendimientosRepository emprendimientosRepository,
                                      IOpcionRepository opcionRepository,
                                      IPreguntaRepository preguntaRepository,
                                      RespuestaManager respuestaManager,
                                      EvaluacionEmprendimientoService evaluacionEmprendimientoService,
                                      EmprendimientoQrService qrService,
                                      AccesoEmprendimientos accesoEmprendimientos,
                                      IAutoevaluacionRepository respuestaRepository,
                                      IFormularioRepository formularioRepository,
                                      LimiteValoracionesPublicas limiteValoraciones) {
        this.opcionRespuestaRepository = opcionRespuestaRepository;
        this.emprendimientosRepository = emprendimientosRepository;
        this.opcionRepository = opcionRepository;
        this.preguntaRepository = preguntaRepository;
        this.respuestaManager = respuestaManager; // NUEVO
        this.evaluacionEmprendimientoService = evaluacionEmprendimientoService;
        this.qrService = qrService;
        this.accesoEmprendimientos = accesoEmprendimientos;
        this.respuestaRepository = respuestaRepository;
        this.formularioRepository = formularioRepository;
        this.limiteValoraciones = limiteValoraciones;
    }

    @Override
    public Page<OpcionRespuestaDTO> findAllByRespuesta(Respuesta respuesta, Pageable pageable) {
        List<OpcionRespuestaDTO> opcionRespuestaDTOs = new ArrayList<>();
        List<OpcionRespuesta> opcionRespuestas = opcionRespuestaRepository.findAllByRespuesta(respuesta);
        if(opcionRespuestas != null) {

            for(OpcionRespuesta opcionRespuesta : opcionRespuestas) {

                OpcionRespuestaDTO existente = opcionRespuestaDTOs.stream()
                        .filter(dto -> dto.getId().equals(opcionRespuesta.getId()))
                        .findFirst()
                        .orElse(null);

                if (existente != null) {
                    if (existente.getOpciones() == null) {
                        existente.setOpciones(new ArrayList<>());
                    }
                    OpcionResponseDTO op = new OpcionResponseDTO();
                    op.setIdOpcion(opcionRespuesta.getOpciones().getIdOpcion());
                    op.setOpcion(opcionRespuesta.getOpciones().getOpcion());
                    existente.getOpciones().add(op);
                    continue;
                }

                OpcionRespuestaDTO nuevo = new OpcionRespuestaDTO();
                nuevo.setId(opcionRespuesta.getId());

                List<OpcionResponseDTO> listaOpciones = new ArrayList<>();
                OpcionResponseDTO op = new OpcionResponseDTO();
                op.setIdOpcion(opcionRespuesta.getOpciones().getIdOpcion());
                op.setOpcion(opcionRespuesta.getOpciones().getOpcion());
                listaOpciones.add(op);
                nuevo.setOpciones(listaOpciones);

                nuevo.setIdRespuesta(opcionRespuesta.getRespuesta().getId());
                nuevo.setValorescala(opcionRespuesta.getValorescala());
                nuevo.setIdEmprendimientos(opcionRespuesta.getEmprendimiento() == null ? 0 : opcionRespuesta.getEmprendimiento().getId());
                nuevo.setIdPregunta(opcionRespuesta.getPregunta() == null ? 0 :  opcionRespuesta.getPregunta().getIdPregunta().intValue());
                nuevo.setPregunta(
                        opcionRespuesta.getPregunta() == null ? null : opcionRespuesta.getPregunta().getPregunta()
                );
                opcionRespuestaDTOs.add(nuevo);
            }

            return  new PageImpl<>(opcionRespuestaDTOs, pageable, opcionRespuestaDTOs.size());
        }
        return new PageImpl<>(List.of(), pageable, opcionRespuestaDTOs.size());
    }

    @Override
    @Transactional
    public List<OpcionRespuestaDTO> save(List<OpcionRespuestaRequestDTO> ls, CustomUserDetails usuario, String ip) {
        Emprendimientos emp = validar(ls, usuario, ip);
        List<OpcionRespuestaDTO> opcionRespuestaDTOs = new ArrayList<>();
        List<OpcionRespuesta> respuestasGuardadas = new ArrayList<>();
        double sumaValores = 0;
        int contador = 0;

        Respuesta cabeceraValoracion = null;
        Respuesta cabeceraAutoevaluacion = null;

        for (OpcionRespuestaRequestDTO opcionRespuesta : ls) {

            Pregunta p = preguntaRepository.findById(opcionRespuesta.getIdsPregunta().longValue())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Pregunta no encontrada"));
            validarEscala(p, opcionRespuesta.getValorescala());

            // AQUÍ ES DONDE ANTES TENÍAS TODO EL BLOQUE GIGANTE DE CABECERAS
            RespuestaManager.ResultadoCabeceras resultado = respuestaManager.obtenerRespuestaCabecera(
                    opcionRespuesta,
                    emp,
                    cabeceraValoracion,
                    cabeceraAutoevaluacion
            );

            Respuesta rp = resultado.getRespuestaPrincipal();
            cabeceraValoracion = resultado.getCabeceraValoracion();
            cabeceraAutoevaluacion = resultado.getCabeceraAutoevaluacion();

            List<OpcionResponseDTO> idsOpciones = new ArrayList<>();
            OpcionRespuesta op = null;

            if (opcionRespuesta.getIdsOpciones() != null && !opcionRespuesta.getIdsOpciones().isEmpty()) {
                for (Integer id : opcionRespuesta.getIdsOpciones()) {
                    op = new OpcionRespuesta();
                    Opciones opc = opcionRepository.findById(id.longValue());
                    op.setRespuesta(rp);
                    op.setOpciones(opc);
                    op.setEmprendimiento(emp);
                    op.setPregunta(p);
                    op.setValorescala(opcionRespuesta.getValorescala());
                    op = opcionRespuestaRepository.save(op);
                    respuestasGuardadas.add(op);

                    OpcionResponseDTO opr = new OpcionResponseDTO();
                    opr.setIdOpcion(op.getOpciones().getIdOpcion());
                    opr.setOpcion(op.getOpciones().getOpcion());
                    idsOpciones.add(opr);
                }
            } else {
                op = new OpcionRespuesta();
                op.setRespuesta(rp);
                op.setOpciones(null);
                op.setEmprendimiento(emp);
                op.setPregunta(p);
                op.setValorescala(opcionRespuesta.getValorescala());
                op = opcionRespuestaRepository.save(op);
                respuestasGuardadas.add(op);
            }

            OpcionRespuestaDTO opcionRespuestaDTO = new OpcionRespuestaDTO();
            opcionRespuestaDTO.setId(op.getId());
            opcionRespuestaDTO.setOpciones(idsOpciones);
            opcionRespuestaDTO.setIdRespuesta(rp.getId());
            opcionRespuestaDTO.setIdPregunta(p.getIdPregunta().intValue());
            opcionRespuestaDTO.setIdEmprendimientos(emp.getId());
            opcionRespuestaDTO.setValorescala(op.getValorescala());

            opcionRespuestaDTOs.add(opcionRespuestaDTO);

        }

        evaluacionEmprendimientoService.procesarEvaluacion(
                emp,
                respuestasGuardadas,
                cabeceraValoracion,
                ls
        );

        return opcionRespuestaDTOs;
    }

    /**
     * Reglas del guardado (RF-07, RNF-03). Devuelve el emprendimiento ya verificado.
     * <ul>
     *   <li>Todas las respuestas: mismo emprendimiento, mismo formulario y mismo {@code tokenQr} (o ninguno).</li>
     *   <li><b>Valoración</b> (pública, con o sin QR): solo {@code EVALUACION_SERVICIO} o
     *       {@code EVALUACION_PRODUCTO}, de un emprendimiento PUBLICADO, y siempre crea una valoración
     *       nueva ({@code idRespuesta} e {@code idRespuestaValoracion} nulos). Con {@code tokenQr}, el
     *       token debe resolver a ese emprendimiento.</li>
     *   <li><b>Autoevaluación</b> o cualquier respuesta que apunte a una cabecera existente
     *       ({@code idRespuesta} o {@code idRespuestaValoracion}): solo con sesión del dueño o de un
     *       ADMINISTRADOR (401 / 403), sin {@code tokenQr}, y las cabeceras deben ser del mismo
     *       emprendimiento.</li>
     * </ul>
     */
    private Emprendimientos validar(List<OpcionRespuestaRequestDTO> ls, CustomUserDetails usuario, String ip) {
        if (ls == null || ls.isEmpty() || ls.stream().anyMatch(Objects::isNull)) {
            throw new DatosInvalidosException(null, "La valoración no contiene respuestas");
        }
        if (ls.stream().anyMatch(r -> r.getIdEmprendimiento() == null)) {
            throw new DatosInvalidosException("idEmprendimiento", "El emprendimiento es obligatorio");
        }
        if (ls.stream().anyMatch(r -> r.getIdsPregunta() == null)) {
            throw new DatosInvalidosException("idsPregunta", "La pregunta es obligatoria");
        }
        OpcionRespuestaRequestDTO primera = ls.get(0);
        Integer idEmprendimiento = primera.getIdEmprendimiento();
        String tipo = primera.getTipoFormulario();
        String tokenQr = token(primera);
        if (ls.stream().anyMatch(r -> !idEmprendimiento.equals(r.getIdEmprendimiento()))) {
            RegistroOperacion.warn(log, MODULO, "guardar_respuestas", "emprendimientos_mezclados", null,
                    "emprendimientoId=" + idEmprendimiento);
            throw new BusinessException(MENSAJE_MISMO_EMPRENDIMIENTO);
        }
        if (ls.stream().anyMatch(r -> !Objects.equals(tipo, r.getTipoFormulario()))) {
            throw new BusinessException(MENSAJE_MISMO_FORMULARIO);
        }
        if (ls.stream().anyMatch(r -> !Objects.equals(tokenQr, token(r)))) {
            RegistroOperacion.warn(log, "qr", "validar_valoracion", "token_mezclado", null);
            throw new BusinessException(MENSAJE_INCOMPATIBLE_QR);
        }
        boolean conCabecera = ls.stream()
                .anyMatch(r -> r.getIdRespuesta() != null || r.getIdRespuestaValoracion() != null);
        if (TIPO_AUTOEVALUACION.equals(tipo) || conCabecera) {
            return validarDelDueno(ls, idEmprendimiento, tokenQr, usuario);
        }
        return validarValoracionPublica(ls, idEmprendimiento, tipo, tokenQr, ip);
    }

    private Emprendimientos validarValoracionPublica(List<OpcionRespuestaRequestDTO> ls, Integer idEmprendimiento,
                                                     String tipo, String tokenQr, String ip) {
        if (!TIPOS_VALORACION.contains(tipo)) {
            throw new BusinessException(MENSAJE_TIPO_INVALIDO);
        }
        validarPreguntasDelFormulario(ls, tipo, idEmprendimiento);
        if (tokenQr != null && !idEmprendimiento.equals(qrService.resolverToken(tokenQr))) {
            RegistroOperacion.warn(log, "qr", "validar_valoracion", "respuestas_incompatibles", null,
                    "emprendimientoId=" + idEmprendimiento);
            throw new BusinessException(MENSAJE_INCOMPATIBLE_QR);
        }
        Emprendimientos emprendimiento = emprendimientosRepository.findById(idEmprendimiento).orElse(null);
        // Como en la vitrina: un emprendimiento que no está publicado no existe para el visitante
        if (emprendimiento == null
                || !EstadoEmprendimiento.PUBLICADO.name().equals(emprendimiento.getEstadoEmprendimiento())) {
            RegistroOperacion.warn(log, MODULO, "guardar_valoracion", "emprendimiento_no_disponible", null,
                    "emprendimientoId=" + idEmprendimiento);
            throw new RecursoNoEncontradoException("Emprendimiento no encontrado");
        }
        // T4.3: el formulario debe ser el del tipo del emprendimiento (producto o servicio)
        if (!TipoFormularioValoracion.para(emprendimiento).equals(tipo)) {
            RegistroOperacion.warn(log, MODULO, "guardar_valoracion", "formulario_no_corresponde", null,
                    "emprendimientoId=" + idEmprendimiento);
            throw new BusinessException(MENSAJE_TIPO_NO_CORRESPONDE);
        }
        // Al final: solo cuentan las valoraciones que pasaron todas las reglas
        if (!limiteValoraciones.permitir(ip, idEmprendimiento)) {
            RegistroOperacion.warn(log, MODULO, "guardar_valoracion", "limite_superado", null,
                    "emprendimientoId=" + idEmprendimiento);
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, CodigoError.DEMASIADAS_SOLICITUDES,
                    MENSAJE_DEMASIADAS);
        }
        return emprendimiento;
    }

    /**
     * La valoración pública trae exactamente las preguntas de su formulario: cada una una sola vez, ninguna de
     * otro formulario y todas las obligatorias (las opcionales se pueden omitir). Así nadie fija el promedio
     * mandando una sola pregunta o la misma repetida. Todos los errores juntos: 400 DATOS_INVALIDOS
     */
    private void validarPreguntasDelFormulario(List<OpcionRespuestaRequestDTO> ls, String tipo, Integer idEmprendimiento) {
        Formulario formulario = formularioRepository.findByTipoFormularioNombre(tipo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Formulario no encontrado para el tipo: " + tipo));
        Map<Long, FormularioPregunta> delFormulario = new LinkedHashMap<>();
        formulario.getFormularioPreguntas().stream()
                .filter(fp -> fp.getPregunta() != null)
                .sorted(Comparator.comparing(fp -> fp.getOrden() == null ? Integer.MAX_VALUE : fp.getOrden()))
                .forEach(fp -> delFormulario.put(fp.getPregunta().getIdPregunta(), fp));

        List<RespuestaError.ErrorDeCampo> errores = new ArrayList<>();
        Set<Long> vistas = new HashSet<>();
        for (OpcionRespuestaRequestDTO r : ls) {
            long id = r.getIdsPregunta().longValue();
            FormularioPregunta fp = delFormulario.get(id);
            if (fp == null) {
                errores.add(new RespuestaError.ErrorDeCampo("idsPregunta",
                        "La pregunta " + id + " no pertenece al formulario " + tipo));
                continue;
            }
            if (!vistas.add(id)) {
                errores.add(new RespuestaError.ErrorDeCampo("idsPregunta", "La pregunta " + id + " está repetida"));
                continue;
            }
            Pregunta pregunta = fp.getPregunta();
            boolean obligatoria = !Boolean.FALSE.equals(fp.getObligatoria());
            boolean conOpciones = r.getIdsOpciones() != null && !r.getIdsOpciones().isEmpty();
            if (TIPO_PREGUNTA_ESCALA.equalsIgnoreCase(pregunta.getTipo())) {
                if (conOpciones) {
                    errores.add(new RespuestaError.ErrorDeCampo("idsOpciones",
                            "La pregunta " + id + " no admite opciones"));
                }
                if (obligatoria && r.getValorescala() == null) {
                    errores.add(new RespuestaError.ErrorDeCampo("valorescala",
                            "La pregunta " + id + " es obligatoria"));
                }
            } else {
                Set<Long> validas = new HashSet<>();
                if (pregunta.getOpciones() != null) {
                    pregunta.getOpciones().forEach(o -> validas.add(o.getIdOpcion()));
                }
                if (conOpciones && r.getIdsOpciones().stream().anyMatch(o -> o == null || !validas.contains(o.longValue()))) {
                    errores.add(new RespuestaError.ErrorDeCampo("idsOpciones",
                            "Hay opciones que no pertenecen a la pregunta " + id));
                }
                if (obligatoria && !conOpciones) {
                    errores.add(new RespuestaError.ErrorDeCampo("idsOpciones",
                            "La pregunta " + id + " es obligatoria"));
                }
            }
        }
        delFormulario.forEach((id, fp) -> {
            if (!Boolean.FALSE.equals(fp.getObligatoria()) && !vistas.contains(id)) {
                errores.add(new RespuestaError.ErrorDeCampo("idsPregunta",
                        "Falta la pregunta " + id + ", que es obligatoria"));
            }
        });
        if (!errores.isEmpty()) {
            RegistroOperacion.warn(log, MODULO, "guardar_valoracion", "preguntas_invalidas", null,
                    "emprendimientoId=" + idEmprendimiento);
            throw new DatosInvalidosException(errores.stream().distinct().toList());
        }
    }

    /**
     * Caso 1 del análisis de valores límite: una calificación fuera de la escala de la pregunta se rechaza
     * antes de guardar (400), así el promedio de una valoración siempre queda en [1, 5]
     */
    static void validarEscala(Pregunta pregunta, Integer valor) {
        if (valor == null || pregunta == null || !TIPO_PREGUNTA_ESCALA.equalsIgnoreCase(pregunta.getTipo())
                || pregunta.getNumeroRespuestas() == null) {
            return;
        }
        if (valor < 1 || valor > pregunta.getNumeroRespuestas()) {
            throw new DatosInvalidosException("valorescala", "La calificación de la pregunta "
                    + pregunta.getIdPregunta() + " debe estar entre 1 y " + pregunta.getNumeroRespuestas());
        }
    }

    private Emprendimientos validarDelDueno(List<OpcionRespuestaRequestDTO> ls, Integer idEmprendimiento,
                                            String tokenQr, CustomUserDetails usuario) {
        if (tokenQr != null) {
            // Desde el QR solo se crea una valoración nueva; nunca una autoevaluación ni respuestas anexas
            RegistroOperacion.warn(log, "qr", "validar_valoracion", "respuestas_incompatibles", null,
                    "emprendimientoId=" + idEmprendimiento);
            throw new BusinessException(MENSAJE_INCOMPATIBLE_QR);
        }
        // 401 sin sesión, 404 si no existe, 403 si es de otro usuario
        Emprendimientos emprendimiento = accesoEmprendimientos.exigirDuenoOAdmin(idEmprendimiento, usuario);
        ls.stream().map(OpcionRespuestaRequestDTO::getIdRespuesta).filter(Objects::nonNull).distinct()
                .forEach(id -> {
                    if (!esDelEmprendimiento(cabecera(id), idEmprendimiento)) {
                        throw new BusinessException(MENSAJE_CABECERA_AJENA);
                    }
                });
        ls.stream().map(OpcionRespuestaRequestDTO::getIdRespuestaValoracion).filter(Objects::nonNull).distinct()
                .forEach(id -> {
                    Respuesta origen = cabecera(id);
                    if (!esDelEmprendimiento(origen, idEmprendimiento)
                            || Boolean.TRUE.equals(origen.getEsAutoEvaluacion())) {
                        throw new BusinessException(MENSAJE_ORIGEN_INVALIDO);
                    }
                });
        RegistroOperacion.info(log, MODULO, "guardar_respuestas_dueno", "autorizado",
                AccesoEmprendimientos.idDe(usuario), "emprendimientoId=" + idEmprendimiento);
        return emprendimiento;
    }

    private Respuesta cabecera(Integer idRespuesta) {
        return respuestaRepository.findById(idRespuesta)
                .orElseThrow(() -> new RecursoNoEncontradoException("Respuesta no encontrada"));
    }

    private static boolean esDelEmprendimiento(Respuesta respuesta, Integer idEmprendimiento) {
        return respuesta.getEmprendimientos() != null
                && idEmprendimiento.equals(respuesta.getEmprendimientos().getId());
    }

    private static String token(OpcionRespuestaRequestDTO respuesta) {
        return StringUtils.hasText(respuesta.getTokenQr()) ? respuesta.getTokenQr().trim() : null;
    }

}
