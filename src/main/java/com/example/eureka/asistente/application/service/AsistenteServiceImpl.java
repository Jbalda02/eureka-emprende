package com.example.eureka.asistente.application.service;

import com.example.eureka.asistente.domain.model.Conversacion;
import com.example.eureka.asistente.domain.model.MensajeAsistente;
import com.example.eureka.asistente.domain.model.PreguntaSugerida;
import com.example.eureka.asistente.infrastructure.dto.request.EnviarMensajeRequestDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.ConversacionDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.ConversacionDetalleDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.MensajeDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.PreguntaSugeridaDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.RespuestaChatDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.UsoDTO;
import com.example.eureka.asistente.port.in.AsistenteService;
import com.example.eureka.asistente.port.out.IConversacionRepository;
import com.example.eureka.asistente.port.out.IMensajeAsistenteRepository;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.ia.domain.model.ConsumoIa;
import com.example.eureka.ia.domain.model.ContextoUsuarioIa;
import com.example.eureka.ia.domain.model.MensajeIa;
import com.example.eureka.ia.domain.model.ModuloIa;
import com.example.eureka.ia.domain.model.ResultadoIa;
import com.example.eureka.ia.domain.model.SolicitudAsistenteIa;
import com.example.eureka.ia.port.in.ContextoIaService;
import com.example.eureka.ia.port.in.ServicioIa;
import com.example.eureka.ia.port.out.IConsumoIaRepository;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.logging.RegistroOperacion;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Asistente conversacional (T5.7, T5.8; RF-18 a RF-22). El orden al enviar: propiedad de la conversación y
 * del emprendimiento (403/404), límite de uso (429), consentimiento (403, en {@link ServicioIa}), contexto
 * del usuario autenticado, respuesta (degradada si el proveedor falla) y persistencia. Si algo falla antes
 * de responder, no se guarda nada.
 */
@Slf4j
@Service
public class AsistenteServiceImpl implements AsistenteService {

    private static final String MODULO = "asistente";

    private final IConversacionRepository conversaciones;
    private final IMensajeAsistenteRepository mensajes;
    private final IEmprendimientosRepository emprendimientos;
    private final IConsumoIaRepository consumos;
    private final ContextoIaService contextoIaService;
    private final ServicioIa servicioIa;
    private final AsistentePersistencia persistencia;
    private final Clock clock;
    private final int limiteMensajes;
    private final Duration ventana;

    public AsistenteServiceImpl(IConversacionRepository conversaciones, IMensajeAsistenteRepository mensajes,
                                IEmprendimientosRepository emprendimientos, IConsumoIaRepository consumos,
                                ContextoIaService contextoIaService, ServicioIa servicioIa,
                                AsistentePersistencia persistencia, Clock clock,
                                @Value("${app.asistente.limite.mensajes:30}") int limiteMensajes,
                                @Value("${app.asistente.limite.ventana:24h}") Duration ventana) {
        this.conversaciones = conversaciones;
        this.mensajes = mensajes;
        this.emprendimientos = emprendimientos;
        this.consumos = consumos;
        this.contextoIaService = contextoIaService;
        this.servicioIa = servicioIa;
        this.persistencia = persistencia;
        this.clock = clock;
        this.limiteMensajes = limiteMensajes;
        this.ventana = ventana == null || ventana.isZero() || ventana.isNegative() ? Duration.ofHours(24) : ventana;
    }

    @Override
    public RespuestaChatDTO enviar(Integer idUsuario, EnviarMensajeRequestDTO datos) {
        exigirUsuario(idUsuario);
        String mensaje = datos.getMensaje() == null ? "" : datos.getMensaje().strip();
        if (mensaje.isEmpty()) {
            throw new BusinessException("El mensaje es obligatorio");
        }
        Conversacion conversacion = datos.getIdConversacion() == null ? null
                : conversacionPropia(datos.getIdConversacion(), idUsuario);
        Integer idEmprendimiento = datos.getIdEmprendimiento() != null ? datos.getIdEmprendimiento()
                : conversacion == null ? null : conversacion.getIdEmprendimiento();
        if (idEmprendimiento != null) {
            exigirEmprendimientoPropio(idEmprendimiento, idUsuario);
        }
        exigirCupo(idUsuario);

        Instant enviado = Instant.now(clock);
        List<MensajeIa> historial = conversacion == null ? List.of() : historial(conversacion.getId());
        ContextoUsuarioIa contexto = contextoIaService.contextoDeUsuario(idUsuario, idEmprendimiento);
        // Exige el consentimiento ASISTENTE (403 sin guardar nada) y nunca falla por el proveedor
        ResultadoIa<String> resultado = servicioIa.responderAsistente(idUsuario, idEmprendimiento,
                new SolicitudAsistenteIa(contexto, historial, mensaje));
        Instant respondido = Instant.now(clock);
        AsistentePersistencia.Intercambio intercambio = persistencia.guardar(conversacion, idUsuario, idEmprendimiento,
                mensaje, resultado, enviado, respondido.isBefore(enviado) ? enviado : respondido);
        RegistroOperacion.info(log, MODULO, "enviar_mensaje", resultado.degradado() ? "degradado" : "ok", idUsuario,
                "conversacionId=" + intercambio.conversacion().getId());
        return new RespuestaChatDTO(intercambio.conversacion().getId(), MensajeDTO.de(intercambio.mensajeUsuario()),
                MensajeDTO.de(intercambio.respuesta()), resultado.mensajeContingencia(), uso(idUsuario));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConversacionDTO> conversaciones(Integer idUsuario) {
        exigirUsuario(idUsuario);
        return conversaciones.findTop50ByIdUsuarioOrderByFechaActualizacionDescIdDesc(idUsuario).stream()
                .map(c -> ConversacionDTO.de(c, mensajes.countByIdConversacion(c.getId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ConversacionDetalleDTO mensajes(Integer idUsuario, Long idConversacion) {
        exigirUsuario(idUsuario);
        Conversacion c = conversacionPropia(idConversacion, idUsuario);
        return new ConversacionDetalleDTO(c.getId(), c.getTitulo(), c.getIdEmprendimiento(),
                mensajes.findByIdConversacionOrderByFechaAscIdAsc(c.getId()).stream().map(MensajeDTO::de).toList());
    }

    @Override
    public List<PreguntaSugeridaDTO> preguntasSugeridas() {
        return Arrays.stream(PreguntaSugerida.values()).map(p -> new PreguntaSugeridaDTO(p.name(), p.getTexto())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public UsoDTO uso(Integer idUsuario) {
        exigirUsuario(idUsuario);
        Instant desde = Instant.now(clock).minus(ventana);
        long usados = consumos.countByIdUsuarioAndModuloAndFechaAfter(idUsuario, ModuloIa.ASISTENTE, desde);
        Instant reinicia = usados == 0 ? null
                : consumos.findFirstByIdUsuarioAndModuloAndFechaAfterOrderByFechaAsc(idUsuario, ModuloIa.ASISTENTE, desde)
                .map(ConsumoIa::getFecha).map(f -> f.plus(ventana)).orElse(null);
        Long restantes = limiteMensajes <= 0 ? null : Math.max(0, limiteMensajes - usados);
        return new UsoDTO(Math.max(0, limiteMensajes), usados, restantes, ventana.toHours(), reinicia);
    }

    // ---------------------------------------------------------------- reglas

    /** RF-21: límite configurable por usuario en una ventana deslizante. 0 o negativo lo desactiva */
    private void exigirCupo(Integer idUsuario) {
        if (limiteMensajes <= 0) {
            return;
        }
        UsoDTO uso = uso(idUsuario);
        if (uso.usados() >= limiteMensajes) {
            RegistroOperacion.warn(log, MODULO, "enviar_mensaje", "limite_alcanzado", idUsuario);
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, CodigoError.LIMITE_ASISTENTE_ALCANZADO,
                    "Alcanzaste el límite de " + limiteMensajes + " mensajes al asistente en " + ventana.toHours()
                            + " horas." + (uso.reiniciaEn() == null ? ""
                            : " Podrás volver a escribir a partir de " + uso.reiniciaEn() + "."));
        }
    }

    private Conversacion conversacionPropia(Long idConversacion, Integer idUsuario) {
        Conversacion c = conversaciones.findById(idConversacion)
                .orElseThrow(() -> new RecursoNoEncontradoException("Conversación no encontrada"));
        if (!Objects.equals(c.getIdUsuario(), idUsuario)) {
            RegistroOperacion.warn(log, MODULO, "acceder_conversacion", "denegado", idUsuario,
                    "conversacionId=" + idConversacion);
            throw new AccesoDenegadoException("No tienes permiso para ver esta conversación");
        }
        return c;
    }

    private void exigirEmprendimientoPropio(Integer idEmprendimiento, Integer idUsuario) {
        Emprendimientos emp = emprendimientos.findById(idEmprendimiento)
                .orElseThrow(() -> new RecursoNoEncontradoException("Emprendimiento no encontrado"));
        Integer idDueno = emp.getUsuarios() == null ? null : emp.getUsuarios().getId();
        if (!Objects.equals(idDueno, idUsuario)) {
            RegistroOperacion.warn(log, MODULO, "enviar_mensaje", "denegado", idUsuario,
                    "emprendimientoId=" + idEmprendimiento);
            throw new AccesoDenegadoException("No tienes permiso para consultar este emprendimiento");
        }
    }

    /** Últimos mensajes en orden cronológico */
    private List<MensajeIa> historial(Long idConversacion) {
        List<MensajeIa> recientes = new ArrayList<>();
        for (MensajeAsistente m : mensajes.findTop10ByIdConversacionOrderByFechaDescIdDesc(idConversacion)) {
            recientes.add(new MensajeIa(m.getRol(), m.getContenido()));
        }
        Collections.reverse(recientes);
        return recientes;
    }

    private static void exigirUsuario(Integer idUsuario) {
        if (idUsuario == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
    }
}
