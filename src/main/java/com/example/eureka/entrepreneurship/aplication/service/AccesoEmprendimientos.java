package com.example.eureka.entrepreneurship.aplication.service;

import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.util.CustomUserDetails;
import com.example.eureka.solicitudes.domain.model.SolicitudAprobacion;
import com.example.eureka.solicitudes.port.out.ISolicitudAprobacionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * Control de propiedad de emprendimientos y de sus solicitudes (RNF-03, IDOR): el usuario autenticado
 * solo opera sobre lo suyo; un ADMINISTRADOR, sobre cualquiera. El id del dueño se toma siempre del
 * token, nunca del cliente.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccesoEmprendimientos {

    static final String AUTORIDAD_ADMINISTRADOR = "ROLE_ADMINISTRADOR";

    private final IEmprendimientosRepository emprendimientosRepository;
    private final ISolicitudAprobacionRepository solicitudRepository;

    /**
     * @return el emprendimiento, si existe y es del usuario o este es ADMINISTRADOR
     * @throws RecursoNoEncontradoException 404 si no existe
     * @throws AccesoDenegadoException      403 si es de otro usuario
     */
    @Transactional(readOnly = true)
    public Emprendimientos exigirDuenoOAdmin(Integer idEmprendimiento, CustomUserDetails usuario) {
        Integer idUsuario = idDe(usuario);
        Emprendimientos emprendimiento = emprendimientosRepository.findById(idEmprendimiento)
                .orElseThrow(() -> new RecursoNoEncontradoException("Emprendimiento no encontrado"));
        if (!esAdministrador(usuario) && !Objects.equals(idDueno(emprendimiento), idUsuario)) {
            log.warn("modulo=emprendimientos operacion=verificar_propiedad resultado=denegado userId={} emprendimientoId={}",
                    idUsuario, idEmprendimiento);
            throw new AccesoDenegadoException("No tienes permiso para acceder a este emprendimiento");
        }
        return emprendimiento;
    }

    /** Lo mismo para una solicitud de aprobación: cuenta el dueño de su emprendimiento */
    @Transactional(readOnly = true)
    public void exigirDuenoOAdminDeSolicitud(Integer idSolicitud, CustomUserDetails usuario) {
        Integer idUsuario = idDe(usuario);
        SolicitudAprobacion solicitud = solicitudRepository.findById(idSolicitud)
                .orElseThrow(() -> new RecursoNoEncontradoException("Solicitud no encontrada"));
        Integer dueno = solicitud.getEmprendimiento() == null ? null : idDueno(solicitud.getEmprendimiento());
        if (!esAdministrador(usuario) && !Objects.equals(dueno, idUsuario)) {
            log.warn("modulo=solicitudes operacion=verificar_propiedad resultado=denegado userId={} solicitudId={}",
                    idUsuario, idSolicitud);
            throw new AccesoDenegadoException("No tienes permiso para acceder a esta solicitud");
        }
    }

    public static boolean esAdministrador(CustomUserDetails usuario) {
        return usuario != null && usuario.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(AUTORIDAD_ADMINISTRADOR::equals);
    }

    public static Integer idDe(CustomUserDetails usuario) {
        if (usuario == null || usuario.getUsuario() == null || usuario.getUsuario().getId() == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
        return usuario.getUsuario().getId();
    }

    private static Integer idDueno(Emprendimientos emprendimiento) {
        return emprendimiento.getUsuarios() == null ? null : emprendimiento.getUsuarios().getId();
    }
}
