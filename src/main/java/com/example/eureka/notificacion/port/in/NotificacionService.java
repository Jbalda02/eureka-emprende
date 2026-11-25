package com.example.eureka.notificacion.port.in;

import com.example.eureka.notificacion.domain.Notificacion;
import com.example.eureka.notificacion.infrastructure.dto.NotificacionDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;

public interface NotificacionService {

    Notificacion crearNotificacion(
            Integer usuarioId,
            String codigoTipo,
            Map<String, Object> parametros,
            String enlace,
            Integer emprendimientoId,
            Integer solicitudId);

    Notificacion crearNotificacionAutoevaluacion(
            Integer usuarioId,
            String codigoTipo,
            String titulo,
            String mensaje,
            String enlace,
            Integer emprendimientoId);

    NotificacionDTO obtenerNotificacionPorId(Integer id);

    /**
     * Notificación del usuario indicado (o de cualquiera si es ADMINISTRADOR): 404 si no existe, 403 si
     * es de otro usuario (RNF-03)
     */
    NotificacionDTO obtenerNotificacionDeUsuario(Integer id, Integer idUsuario, boolean esAdministrador);

    Page<NotificacionDTO> obtenerNotificaciones(Integer usuarioId, Pageable pageable);

    List<NotificacionDTO> obtenerNoLeidas(Integer usuarioId);

    List<NotificacionDTO> obtenerUltimas(Integer usuarioId);

    Integer contarNoLeidas(Integer usuarioId);

    void marcarComoLeida(Integer notificacionId, Integer usuarioId);

    void marcarTodasComoLeidas(Integer usuarioId);

    void eliminar(Integer notificacionId, Integer usuarioId);

    void limpiarNotificacionesAntiguas(int diasAntiguedad);

    String procesarPlantilla(String plantilla, Map<String, Object> parametros);

    NotificacionDTO toDTO(Notificacion n);

}