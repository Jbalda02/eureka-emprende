package com.example.eureka.consentimiento.application.service;

import com.example.eureka.auth.port.out.IUserRepository;
import com.example.eureka.consentimiento.domain.exception.ConsentimientoRequeridoException;
import com.example.eureka.consentimiento.domain.model.AlcanceConsentimiento;
import com.example.eureka.consentimiento.domain.model.ConsentimientoIa;
import com.example.eureka.consentimiento.domain.model.DocumentoConsentimientoIa;
import com.example.eureka.consentimiento.domain.model.EstadoConsentimiento;
import com.example.eureka.consentimiento.domain.model.ResultadoConsentimiento;
import com.example.eureka.consentimiento.infrastructure.dto.response.DocumentoConsentimientoDTO;
import com.example.eureka.consentimiento.infrastructure.dto.response.EstadoConsentimientoDTO;
import com.example.eureka.consentimiento.infrastructure.dto.response.RegistroConsentimientoDTO;
import com.example.eureka.consentimiento.port.in.ConsentimientoIaService;
import com.example.eureka.consentimiento.port.out.IConsentimientoIaRepository;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.logging.RegistroOperacion;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ConsentimientoIaServiceImpl implements ConsentimientoIaService {

    private static final String MODULO = "consentimiento_ia";

    private final IConsentimientoIaRepository repositorio;
    private final IUserRepository usuarios;
    private final Clock clock;

    @Override
    public DocumentoConsentimientoDTO documentoVigente() {
        return new DocumentoConsentimientoDTO(DocumentoConsentimientoIa.VERSION, DocumentoConsentimientoIa.TITULO,
                DocumentoConsentimientoIa.TEXTO, DocumentoConsentimientoIa.ALCANCE,
                DocumentoConsentimientoIa.DATOS_QUE_SE_ENVIAN, DocumentoConsentimientoIa.DATOS_QUE_NUNCA_SE_ENVIAN,
                DocumentoConsentimientoIa.FECHA_PUBLICACION);
    }

    @Override
    @Transactional(readOnly = true)
    public EstadoConsentimientoDTO estado(Integer idUsuario) {
        exigirUsuario(idUsuario);
        return estadoDe(ultimo(idUsuario));
    }

    @Override
    @Transactional
    public EstadoConsentimientoDTO registrar(Integer idUsuario, String version, boolean aceptado) {
        exigirUsuario(idUsuario);
        String operacion = aceptado ? "aceptar" : "rechazar";
        String versionRecibida = version == null ? "" : version.trim();
        if (!DocumentoConsentimientoIa.VERSION.equals(versionRecibida)) {
            RegistroOperacion.warn(log, MODULO, operacion, "version_desactualizada", idUsuario);
            throw new BusinessException(HttpStatus.CONFLICT, CodigoError.CONSENTIMIENTO_VERSION_DESACTUALIZADA,
                    "La versión " + versionRecibida + " del consentimiento ya no está vigente. Revisa la versión "
                            + DocumentoConsentimientoIa.VERSION + ".");
        }
        ConsentimientoIa registro = repositorio.save(ConsentimientoIa.registrar(idUsuario,
                DocumentoConsentimientoIa.VERSION,
                AlcanceConsentimiento.serializar(DocumentoConsentimientoIa.ALCANCE),
                aceptado ? ResultadoConsentimiento.ACEPTADO : ResultadoConsentimiento.RECHAZADO,
                Instant.now(clock)));
        RegistroOperacion.info(log, MODULO, operacion, "registrado", idUsuario);
        return estadoDe(registro);
    }

    @Override
    @Transactional
    public EstadoConsentimientoDTO revocar(Integer idUsuario) {
        exigirUsuario(idUsuario);
        ConsentimientoIa ultimo = ultimo(idUsuario);
        if (ultimo == null || ultimo.getResultado() != ResultadoConsentimiento.ACEPTADO) {
            RegistroOperacion.info(log, MODULO, "revocar", "sin_cambios", idUsuario);
            return estadoDe(ultimo);
        }
        // Conserva la versión y el alcance de lo que se revoca (también si era una versión anterior)
        ConsentimientoIa revocado = repositorio.save(ConsentimientoIa.registrar(idUsuario, ultimo.getVersion(),
                ultimo.getAlcance(), ResultadoConsentimiento.REVOCADO, Instant.now(clock)));
        RegistroOperacion.info(log, MODULO, "revocar", "registrado", idUsuario);
        return estadoDe(revocado);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RegistroConsentimientoDTO> historial(Integer idUsuario) {
        exigirUsuario(idUsuario);
        return repositorio.findByIdUsuarioOrderByFechaDecisionDescIdDesc(idUsuario).stream()
                .map(RegistroConsentimientoDTO::de)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RegistroConsentimientoDTO> historialDeUsuario(Integer idUsuario) {
        if (idUsuario == null || !usuarios.existsById(idUsuario)) {
            throw new RecursoNoEncontradoException("Usuario no encontrado");
        }
        return historial(idUsuario);
    }

    @Override
    @Transactional(readOnly = true, noRollbackFor = ConsentimientoRequeridoException.class)
    public void exigirConsentimientoVigente(Integer idUsuarioTitular, AlcanceConsentimiento alcance, String operacion) {
        ConsentimientoIa ultimo = idUsuarioTitular == null ? null : ultimo(idUsuarioTitular);
        boolean vigente = ultimo != null
                && ultimo.estaCompleto()
                && ultimo.getResultado() == ResultadoConsentimiento.ACEPTADO
                && DocumentoConsentimientoIa.VERSION.equals(ultimo.getVersion())
                && alcance != null
                && ultimo.alcances().contains(alcance);
        if (!vigente) {
            RegistroOperacion.warn(log, "ia", operacion, "bloqueado_sin_consentimiento", idUsuarioTitular);
            throw new ConsentimientoRequeridoException();
        }
    }

    // ---------------------------------------------------------------- utilidades

    private ConsentimientoIa ultimo(Integer idUsuario) {
        return repositorio.findFirstByIdUsuarioOrderByFechaDecisionDescIdDesc(idUsuario).orElse(null);
    }

    private static void exigirUsuario(Integer idUsuario) {
        if (idUsuario == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
    }

    static EstadoConsentimientoDTO estadoDe(ConsentimientoIa ultimo) {
        if (ultimo == null) {
            return new EstadoConsentimientoDTO(false, EstadoConsentimiento.SIN_REGISTRO, true,
                    DocumentoConsentimientoIa.VERSION, null, List.of(), null);
        }
        EstadoConsentimiento estado = switch (ultimo.getResultado()) {
            case ACEPTADO -> DocumentoConsentimientoIa.VERSION.equals(ultimo.getVersion()) && ultimo.estaCompleto()
                    ? EstadoConsentimiento.ACEPTADO : EstadoConsentimiento.VERSION_ANTERIOR;
            case RECHAZADO -> EstadoConsentimiento.RECHAZADO;
            case REVOCADO -> EstadoConsentimiento.REVOCADO;
        };
        return new EstadoConsentimientoDTO(estado == EstadoConsentimiento.ACEPTADO, estado, estado.requiereDecision(),
                DocumentoConsentimientoIa.VERSION, ultimo.getVersion(), ultimo.alcances(), ultimo.getFechaDecision());
    }
}
