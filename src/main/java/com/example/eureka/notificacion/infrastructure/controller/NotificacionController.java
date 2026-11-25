package com.example.eureka.notificacion.infrastructure.controller;


import com.example.eureka.entrepreneurship.aplication.service.AccesoEmprendimientos;
import com.example.eureka.notificacion.domain.Notificacion;
import com.example.eureka.notificacion.infrastructure.dto.NotificacionDTO;
import com.example.eureka.notificacion.infrastructure.dto.request.NotificacionRequestDTO;
import com.example.eureka.notificacion.port.in.NotificacionService;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.util.CustomUserDetails;
import com.example.eureka.shared.util.PageResponseDTO;
import com.example.eureka.shared.util.SecurityUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Notificaciones del usuario autenticado (RNF-03, IDOR). El parámetro {@code usuarioId} que envía el
 * frontend es ahora OPCIONAL y no decide de quién son las notificaciones:
 * <ul>
 *   <li>Sin {@code usuarioId}, o con el propio: se opera sobre las del usuario del token.</li>
 *   <li>Con el de otro usuario: las consultas (no leídas, últimas, contar) solo las puede hacer un
 *       ADMINISTRADOR; marcar como leída y eliminar, nadie (403), ni siquiera un administrador.</li>
 *   <li>Crear notificaciones a mano y limpiar las antiguas: solo ADMINISTRADOR.</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/v1/notificacion")
@RequiredArgsConstructor
public class NotificacionController {

    private final NotificacionService notificacionService;

    private final SecurityUtils securityUtils;

    private final ObjectMapper objectMapper;

    /**
     * Crear una notificación para cualquier usuario: solo ADMINISTRADOR (antes, cualquier sesión podía
     * enviar notificaciones a nombre del sistema a otro usuario). El sistema crea las suyas internamente.
     * Se serializa con el ObjectMapper de la aplicación, que sí conoce las fechas de Java
     */
    @PostMapping()
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<?>  crearNotificacion(@RequestBody NotificacionRequestDTO  notificacionRequestDTO)
            throws JsonProcessingException {
        Notificacion notificacion = notificacionService.crearNotificacion(notificacionRequestDTO.getUsuarioId(),
                notificacionRequestDTO.getCodigoTipo(),
                notificacionRequestDTO.getParametros(),
                notificacionRequestDTO.getEnlace(),
                notificacionRequestDTO.getEmprendimientoId(),
                notificacionRequestDTO.getSolicitudId());

        String notificacionJson = objectMapper.writeValueAsString(notificacion);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of(
                        "mensaje", "Notificacion creada exitosamente",
                        "data", notificacionJson
                ));
    }

    @GetMapping
    public ResponseEntity<PageResponseDTO<NotificacionDTO>> obtenerNotificacion(
            @RequestParam(value = "page", required = false, defaultValue = "0") int page,
            @RequestParam(value = "size", required = false, defaultValue = "10") int size) {

        Integer idUsuario = securityUtils.getIdUsuarioAutenticado();
        Pageable pageable = PageRequest.of(page, size);

        Page<NotificacionDTO> pageNotificaciones =
                notificacionService.obtenerNotificaciones(idUsuario, pageable);

        return ResponseEntity.ok(PageResponseDTO.fromPage(pageNotificaciones));
    }

    @GetMapping("/no-leidas")
    public ResponseEntity<?>  obtenerNoLeidas(@RequestParam(value = "usuarioId", required = false) Integer usuarioId,
                                              @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(notificacionService.obtenerNoLeidas(paraConsultar(usuarioId, principal)));
    }

    @GetMapping("/ultimas")
    public ResponseEntity<?>  obtenerUltimas(@RequestParam(value = "usuarioId", required = false) Integer usuarioId,
                                             @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(notificacionService.obtenerUltimas(paraConsultar(usuarioId, principal)));
    }

    @GetMapping("/contar-no-leidas")
    public ResponseEntity<?>  contarNoLeidas(@RequestParam(value = "usuarioId", required = false) Integer usuarioId,
                                             @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(notificacionService.contarNoLeidas(paraConsultar(usuarioId, principal)));
    }

    @PutMapping("/marcar-leida")
    public ResponseEntity<?>  marcarComoLeida(@RequestParam(value = "usuarioId", required = false) Integer usuarioId,
                                              @RequestParam(value = "notificacionId") Integer notificacionId,
                                              @AuthenticationPrincipal CustomUserDetails principal) {
        // El servicio además comprueba que la notificación sea del usuario del token
        notificacionService.marcarComoLeida(notificacionId, paraModificar(usuarioId, principal));
        return ResponseEntity.status(HttpStatus.OK)
                .body(Map.of(
                        "mensaje", "Realizado exitosamente",
                        "estado", 200
                ));
    }

    @PutMapping("/marcar-todas-leidas")
    public ResponseEntity<?>  marcarTodasComoLeidas(@RequestParam(value = "usuarioId", required = false) Integer usuarioId,
                                                    @AuthenticationPrincipal CustomUserDetails principal) {
        notificacionService.marcarTodasComoLeidas(paraModificar(usuarioId, principal));
        return ResponseEntity.status(HttpStatus.OK)
                .body(Map.of(
                        "mensaje", "Realizado exitosamente",
                        "estado", 200
                ));
    }

    @DeleteMapping()
    public ResponseEntity<?>  eliminar(@RequestParam(value = "usuarioId", required = false) Integer usuarioId,
                                       @RequestParam(value = "notificacionId") Integer notificacionId,
                                       @AuthenticationPrincipal CustomUserDetails principal) {
        notificacionService.eliminar(notificacionId, paraModificar(usuarioId, principal));
        return ResponseEntity.status(HttpStatus.OK)
                .body(Map.of(
                        "mensaje", "Eliminado exitosamente",
                        "estado", 200
                ));
    }

    /** Borra notificaciones leídas antiguas de TODOS los usuarios: solo ADMINISTRADOR */
    @PutMapping("/limpiar-antiguas")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<?>  limpiarNotificacionesAntiguas(@RequestParam(value = "diasAntiguedad") Integer dias){
        notificacionService.limpiarNotificacionesAntiguas(dias);
        return ResponseEntity.status(HttpStatus.OK)
                .body(Map.of(
                        "mensaje", "Realizado exitosamente",
                        "estado", 200
                ));
    }

    /** La propia o, para un ADMINISTRADOR, cualquiera; 404 si no existe (antes respondía 200 vacío) */
    @GetMapping("/{id}")
    public ResponseEntity<?>  obtenerNotificacionPorId(@PathVariable("id") Integer id,
                                                       @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(notificacionService.obtenerNotificacionDeUsuario(id,
                AccesoEmprendimientos.idDe(principal), AccesoEmprendimientos.esAdministrador(principal)));
    }

    // ---------------------------------------------------------------- de quién son las notificaciones

    /** Consultas: la propia; la de otro usuario, solo ADMINISTRADOR */
    private static Integer paraConsultar(Integer usuarioId, CustomUserDetails principal) {
        Integer propio = AccesoEmprendimientos.idDe(principal);
        if (usuarioId == null || usuarioId.equals(propio) || AccesoEmprendimientos.esAdministrador(principal)) {
            return usuarioId == null ? propio : usuarioId;
        }
        log.warn("modulo=notificaciones operacion=consultar resultado=denegado userId={} usuarioIdSolicitado={}",
                propio, usuarioId);
        throw new AccesoDenegadoException("No tienes permiso para ver las notificaciones de otro usuario");
    }

    /** Modificaciones: solo las propias, para cualquier rol */
    private static Integer paraModificar(Integer usuarioId, CustomUserDetails principal) {
        Integer propio = AccesoEmprendimientos.idDe(principal);
        if (usuarioId != null && !usuarioId.equals(propio)) {
            log.warn("modulo=notificaciones operacion=modificar resultado=denegado userId={} usuarioIdSolicitado={}",
                    propio, usuarioId);
            throw new AccesoDenegadoException("No tienes permiso para modificar las notificaciones de otro usuario");
        }
        return propio;
    }
}
