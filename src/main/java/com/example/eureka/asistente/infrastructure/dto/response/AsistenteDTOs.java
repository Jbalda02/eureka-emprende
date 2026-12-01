package com.example.eureka.asistente.infrastructure.dto.response;

import com.example.eureka.asistente.domain.model.Conversacion;
import com.example.eureka.asistente.domain.model.MensajeAsistente;

import java.time.Instant;
import java.util.List;

/** Cuerpos de respuesta del asistente (contrato: docs/api/asistente.md) */
public final class AsistenteDTOs {

    private AsistenteDTOs() {
    }

    /** @param origen IA o PLANTILLA en las respuestas; null en los mensajes del usuario */
    public record MensajeDTO(Long id, String rol, String contenido, Instant fecha, String origen, boolean degradado) {

        public static MensajeDTO de(MensajeAsistente m) {
            return new MensajeDTO(m.getId(), m.getRol().name(), m.getContenido(), m.getFecha(),
                    m.getOrigen() == null ? null : m.getOrigen().name(), m.isDegradado());
        }
    }

    /**
     * @param restantes  null si no hay límite
     * @param reiniciaEn cuándo se libera el próximo mensaje; null si no hay mensajes en la ventana
     */
    public record UsoDTO(int limite, long usados, Long restantes, long ventanaHoras, Instant reiniciaEn) {
    }

    public record RespuestaChatDTO(Long idConversacion, MensajeDTO mensajeUsuario, MensajeDTO respuesta,
                                   String mensajeContingencia, UsoDTO uso) {
    }

    public record ConversacionDTO(Long id, String titulo, Integer idEmprendimiento, Instant fechaCreacion,
                                  Instant fechaActualizacion, long totalMensajes) {

        public static ConversacionDTO de(Conversacion c, long totalMensajes) {
            return new ConversacionDTO(c.getId(), c.getTitulo(), c.getIdEmprendimiento(), c.getFechaCreacion(),
                    c.getFechaActualizacion(), totalMensajes);
        }
    }

    public record ConversacionDetalleDTO(Long id, String titulo, Integer idEmprendimiento, List<MensajeDTO> mensajes) {
    }

    public record PreguntaSugeridaDTO(String codigo, String texto) {
    }
}
