package com.example.eureka.entrepreneurship.aplication.service;

import com.example.eureka.entrepreneurship.domain.model.EmprendimientoQr;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.domain.model.EstadoQr;
import com.example.eureka.entrepreneurship.domain.model.TipoFormularioValoracion;
import com.example.eureka.entrepreneurship.infrastructure.dto.response.QrResolucionDTO;
import com.example.eureka.entrepreneurship.port.in.EmprendimientoQrService;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientoQrRepository;
import com.example.eureka.shared.enums.EstadoEmprendimiento;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.logging.RegistroOperacion;
import com.example.eureka.shared.util.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * QR permanente de cada emprendimiento (RF-06). El token es un UUID aleatorio: no se deriva del id, así
 * que no se puede adivinar el QR de otro emprendimiento. Los logs (RNF-15) nunca llevan el token.
 * Contrato: docs/api/qr.md.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmprendimientoQrServiceImpl implements EmprendimientoQrService {

    static final String MODULO = "qr";
    static final String MENSAJE_QR_NO_ENCONTRADO = "Código QR no encontrado";
    static final String MENSAJE_QR_NO_DISPONIBLE = "Este código QR ya no está disponible";
    static final String MENSAJE_NO_PUBLICADO = "El código QR solo está disponible para emprendimientos publicados";
    static final String MENSAJE_QR_INACTIVO = "El código QR de este emprendimiento no está activo";

    /** UUID en su forma canónica de 36 caracteres (la que generan PostgreSQL y {@link UUID#toString()}) */
    private static final Pattern FORMATO_TOKEN = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

    private final IEmprendimientoQrRepository qrRepository;
    private final AccesoEmprendimientos accesoEmprendimientos;

    @Override
    @Transactional
    public String obtenerToken(Integer idEmprendimiento, CustomUserDetails usuario) {
        Emprendimientos emprendimiento = accesoEmprendimientos.exigirDuenoOAdmin(idEmprendimiento, usuario);
        Integer idUsuario = AccesoEmprendimientos.idDe(usuario);
        exigirPublicado(emprendimiento, "obtener", idUsuario);
        EmprendimientoQr qr = qrRepository.findByEmprendimientoId(idEmprendimiento)
                .orElseGet(() -> crear(emprendimiento, idUsuario));
        if (!qr.estaActivo()) {
            RegistroOperacion.warn(log, MODULO, "obtener", resultadoInactivo(qr), idUsuario, detalle(idEmprendimiento));
            throw noDisponible(MENSAJE_QR_INACTIVO);
        }
        return qr.getTokenPublico();
    }

    @Override
    @Transactional(readOnly = true)
    public Integer resolverToken(String token) {
        return emprendimientoDelToken(token).getId();
    }

    @Override
    @Transactional(readOnly = true)
    public QrResolucionDTO resolver(String token) {
        Emprendimientos emprendimiento = emprendimientoDelToken(token);
        return new QrResolucionDTO(emprendimiento.getId(), TipoFormularioValoracion.para(emprendimiento),
                emprendimiento.getNombreComercial());
    }

    private Emprendimientos emprendimientoDelToken(String token) {
        String normalizado = token == null ? "" : token.trim().toLowerCase(Locale.ROOT);
        if (!FORMATO_TOKEN.matcher(normalizado).matches()) {
            // No se consulta la base: un token que no es un UUID no puede existir
            RegistroOperacion.warn(log, MODULO, "resolver", "formato_invalido", null);
            throw new RecursoNoEncontradoException(MENSAJE_QR_NO_ENCONTRADO);
        }
        EmprendimientoQr qr = qrRepository.findByTokenPublico(normalizado).orElse(null);
        if (qr == null) {
            RegistroOperacion.warn(log, MODULO, "resolver", "no_encontrado", null);
            throw new RecursoNoEncontradoException(MENSAJE_QR_NO_ENCONTRADO);
        }
        Emprendimientos emprendimiento = qr.getEmprendimiento();
        if (!qr.estaActivo()) {
            RegistroOperacion.warn(log, MODULO, "resolver", resultadoInactivo(qr), null,
                    detalle(emprendimiento.getId()));
            throw noDisponible(MENSAJE_QR_NO_DISPONIBLE);
        }
        if (!estaPublicado(emprendimiento)) {
            RegistroOperacion.warn(log, MODULO, "resolver", "emprendimiento_no_publicado", null,
                    detalle(emprendimiento.getId()));
            throw noDisponible(MENSAJE_QR_NO_DISPONIBLE);
        }
        RegistroOperacion.info(log, MODULO, "resolver", "resuelto", null, detalle(emprendimiento.getId()));
        return emprendimiento;
    }

    @Override
    @Transactional
    public void crearSiNoExiste(Emprendimientos emprendimiento, Integer idUsuario) {
        if (qrRepository.insertarSiNoExiste(emprendimiento.getId(), nuevoToken()) > 0) {
            RegistroOperacion.info(log, MODULO, "crear", "creado", idUsuario, detalle(emprendimiento.getId()));
        }
    }

    @Override
    @Transactional
    public String regenerar(Integer idEmprendimiento, CustomUserDetails usuario) {
        Emprendimientos emprendimiento = accesoEmprendimientos.exigirDuenoOAdmin(idEmprendimiento, usuario);
        Integer idUsuario = AccesoEmprendimientos.idDe(usuario);
        exigirPublicado(emprendimiento, "regenerar", idUsuario);
        EmprendimientoQr qr = qrRepository.findByEmprendimientoId(idEmprendimiento).orElse(null);
        if (qr == null) {
            return crear(emprendimiento, idUsuario).getTokenPublico();
        }
        qr.setTokenPublico(nuevoToken());
        qr.setEstadoQr(EstadoQr.ACTIVO);
        qr.setFechaRevocacion(null);
        String token = qrRepository.save(qr).getTokenPublico();
        RegistroOperacion.info(log, MODULO, "regenerar", "regenerado", idUsuario, detalle(idEmprendimiento));
        return token;
    }

    private EmprendimientoQr crear(Emprendimientos emprendimiento, Integer idUsuario) {
        crearSiNoExiste(emprendimiento, idUsuario);
        return qrRepository.findByEmprendimientoId(emprendimiento.getId())
                .orElseThrow(() -> new IllegalStateException(
                        "No se pudo crear el QR del emprendimiento " + emprendimiento.getId()));
    }

    private void exigirPublicado(Emprendimientos emprendimiento, String operacion, Integer idUsuario) {
        if (!estaPublicado(emprendimiento)) {
            RegistroOperacion.warn(log, MODULO, operacion, "emprendimiento_no_publicado", idUsuario,
                    detalle(emprendimiento.getId()));
            throw noDisponible(MENSAJE_NO_PUBLICADO);
        }
    }

    private static boolean estaPublicado(Emprendimientos emprendimiento) {
        return emprendimiento != null
                && EstadoEmprendimiento.PUBLICADO.name().equals(emprendimiento.getEstadoEmprendimiento());
    }

    private static String resultadoInactivo(EmprendimientoQr qr) {
        return "qr_" + qr.getEstadoQr().name().toLowerCase(Locale.ROOT);
    }

    private static BusinessException noDisponible(String mensaje) {
        return new BusinessException(HttpStatus.GONE, CodigoError.QR_NO_DISPONIBLE, mensaje);
    }

    private static String nuevoToken() {
        return UUID.randomUUID().toString();
    }

    private static String detalle(Integer idEmprendimiento) {
        return "emprendimientoId=" + idEmprendimiento;
    }
}
