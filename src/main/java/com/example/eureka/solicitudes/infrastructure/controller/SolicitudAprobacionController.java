package com.example.eureka.solicitudes.infrastructure.controller;

import com.example.eureka.entrepreneurship.aplication.service.AccesoEmprendimientos;
import com.example.eureka.entrepreneurship.infrastructure.dto.response.EmprendimientoDetallesDTO;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.solicitudes.infrastructure.dto.SolicitudAprobacionListadoDTO;
import com.example.eureka.solicitudes.infrastructure.dto.SolicitudAprobacionDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.shared.VistaEmprendedorDTO;
import com.example.eureka.solicitudes.application.service.SolicitudAprobacionService;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.shared.util.CustomUserDetails;
import com.example.eureka.shared.util.PageResponseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Solicitudes de aprobación de emprendimientos. Los errores usan el cuerpo uniforme de
 * docs/api/errores.md: el mensaje está en {@code message}, ya no en {@code error}. Los endpoints
 * /admin exigen el rol ADMINISTRADOR (RNF-03; antes bastaba cualquier sesión).
 */
@Slf4j
@RestController
@RequestMapping("/v1/solicitudes")
@RequiredArgsConstructor
public class SolicitudAprobacionController {

    private final SolicitudAprobacionService solicitudService;
    private final AccesoEmprendimientos accesoEmprendimientos;

    // ============= ENDPOINTS EMPRENDEDOR =============

    /**
     * Obtener vista del emprendedor (datos actuales + pendientes si existen)
     */
    @GetMapping("/emprendimiento/{id}/mi-vista")
    public ResponseEntity<VistaEmprendedorDTO> obtenerMiVista(
            @PathVariable Integer id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        // RNF-03: el dueño o un ADMINISTRADOR (el panel de solicitudes del administrador también la usa)
        accesoEmprendimientos.exigirDuenoOAdmin(id, userDetails);
        log.info("Obteniendo vista para emprendimiento: {}", id);
        VistaEmprendedorDTO vista = solicitudService.obtenerVistaEmprendedor(id);
        return ResponseEntity.ok(vista);
    }

    /**
     * Enviar emprendimiento para aprobación
     */
    @PostMapping("/emprendimiento/{id}/enviar")
    public ResponseEntity<?> enviarParaAprobacion(
            @PathVariable Integer id,
            @RequestBody EmprendimientoDetallesDTO datosCompletos,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        accesoEmprendimientos.exigirDuenoOAdmin(id, userDetails);
        log.info("Enviando solicitud de emprendimiento: {}", id);
        var solicitud = solicitudService.crearSolicitud(id, datosCompletos, usuarioDe(userDetails));
        return ResponseEntity.ok(Map.of(
                "mensaje", "Solicitud enviada correctamente",
                "solicitudId", solicitud.getId(),
                "estado", solicitud.getEstadoSolicitud()
        ));
    }

    /**
     * Guardar propuesta de cambios para un emprendimiento PUBLICADO
     * (crea solicitud de ACTUALIZACION o modifica cuando está EN_REVISION)
     */
    @PostMapping("/emprendimiento/{id}/propuesta")
    public ResponseEntity<?> guardarPropuesta(
            @PathVariable Integer id,
            @RequestBody EmprendimientoDetallesDTO datosPropuestos,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        accesoEmprendimientos.exigirDuenoOAdmin(id, userDetails);
        log.info("Guardando propuesta para emprendimiento: {}", id);
        var solicitud = solicitudService.guardarPropuesta(id, datosPropuestos, usuarioDe(userDetails));

        SolicitudAprobacionDTO dto = SolicitudAprobacionDTO.builder()
                .id(solicitud.getId())
                .emprendimientoId(solicitud.getEmprendimiento().getId())
                .nombreEmprendimiento(solicitud.getEmprendimiento().getNombreComercial())
                .tipoSolicitud(solicitud.getTipoSolicitud())
                .estadoSolicitud(solicitud.getEstadoSolicitud())
                .fechaSolicitud(solicitud.getFechaSolicitud())
                .build();
        return ResponseEntity.ok(dto);
    }

    /**
     * Modificar y reenviar solicitud con observaciones
     */
    @PutMapping("/{solicitudId}/modificar-reenviar")
    public ResponseEntity<?> modificarYReenviar(
            @PathVariable Integer solicitudId,
            @RequestBody EmprendimientoDetallesDTO datosActualizados,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        accesoEmprendimientos.exigirDuenoOAdminDeSolicitud(solicitudId, userDetails);
        log.info("Modificando solicitud: {}", solicitudId);
        solicitudService.modificarYReenviar(solicitudId, datosActualizados, usuarioDe(userDetails));
        return ResponseEntity.ok(Map.of("mensaje", "Solicitud modificada y reenviada correctamente"));
    }

    // ============= ENDPOINTS ADMIN =============

    /**
     * Listar todas las solicitudes pendientes
     */
    @GetMapping("/admin/pendientes")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<PageResponseDTO<SolicitudAprobacionListadoDTO>> listarSolicitudesPendientes(
            @PageableDefault(size = 10, sort = "fechaSolicitud", direction = Sort.Direction.ASC)
            Pageable pageable
    ) {
        log.info("Listando solicitudes pendientes");
        return ResponseEntity.ok(solicitudService.listarPendientes(pageable));
    }

    /**
     * Obtener detalle de solicitud con comparación
     */
    @GetMapping("/admin/{solicitudId}/detalle")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<Map<String, Object>> obtenerDetalleSolicitud(@PathVariable Integer solicitudId) {
        log.info("Obteniendo detalle de solicitud: {}", solicitudId);
        return ResponseEntity.ok(solicitudService.obtenerDetalleConComparacion(solicitudId));
    }

    /**
     * Obtener historial de una solicitud
     */
    @GetMapping("/admin/{solicitudId}/historial")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<List<Map<String, Object>>> obtenerHistorial(@PathVariable Integer solicitudId) {
        log.info("Obteniendo historial de solicitud: {}", solicitudId);
        return ResponseEntity.ok(solicitudService.obtenerHistorial(solicitudId));
    }

    /**
     * Aprobar solicitud
     */
    @PostMapping("/admin/{solicitudId}/aprobar")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<?> aprobarSolicitud(
            @PathVariable Integer solicitudId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        log.info("Aprobando solicitud: {}", solicitudId);
        solicitudService.aprobarSolicitud(solicitudId, usuarioDe(userDetails));
        return ResponseEntity.ok(Map.of(
                "mensaje", "Solicitud aprobada correctamente",
                "solicitudId", solicitudId
        ));
    }

    /**
     * Rechazar solicitud
     */
    @PostMapping("/admin/{solicitudId}/rechazar")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<?> rechazarSolicitud(
            @PathVariable Integer solicitudId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String motivo = body == null ? null : body.get("motivo");
        if (motivo == null || motivo.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, CodigoError.DATOS_INVALIDOS,
                    "Debe proporcionar un motivo de rechazo");
        }
        log.info("Rechazando solicitud: {}", solicitudId);
        solicitudService.rechazarSolicitud(solicitudId, motivo, usuarioDe(userDetails));
        return ResponseEntity.ok(Map.of(
                "mensaje", "Solicitud rechazada correctamente",
                "solicitudId", solicitudId
        ));
    }

    /**
     * Enviar observaciones para modificación
     */
    @PostMapping("/admin/{solicitudId}/observaciones")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<?> enviarObservaciones(
            @PathVariable Integer solicitudId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String observaciones = body == null ? null : body.get("observaciones");
        if (observaciones == null || observaciones.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, CodigoError.DATOS_INVALIDOS,
                    "Debe proporcionar observaciones");
        }
        log.info("Enviando observaciones para solicitud: {}", solicitudId);
        solicitudService.enviarObservaciones(solicitudId, observaciones, usuarioDe(userDetails));
        return ResponseEntity.ok(Map.of(
                "mensaje", "Observaciones enviadas correctamente",
                "solicitudId", solicitudId
        ));
    }

    private static Usuarios usuarioDe(CustomUserDetails userDetails) {
        if (userDetails == null || userDetails.getUsuario() == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
        return userDetails.getUsuario();
    }
}
