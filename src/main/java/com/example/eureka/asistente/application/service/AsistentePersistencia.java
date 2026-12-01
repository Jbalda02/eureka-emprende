package com.example.eureka.asistente.application.service;

import com.example.eureka.asistente.domain.model.Conversacion;
import com.example.eureka.asistente.domain.model.MensajeAsistente;
import com.example.eureka.asistente.port.out.IConversacionRepository;
import com.example.eureka.asistente.port.out.IMensajeAsistenteRepository;
import com.example.eureka.ia.domain.model.OrigenRespuestaIa;
import com.example.eureka.ia.domain.model.ResultadoIa;
import com.example.eureka.ia.domain.model.RolMensajeIa;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Guarda el intercambio (conversación nueva si hace falta, mensaje del usuario y respuesta) en una sola
 * transacción, después de la llamada a la IA y fuera de ella.
 */
@Component
@RequiredArgsConstructor
public class AsistentePersistencia {

    private final IConversacionRepository conversaciones;
    private final IMensajeAsistenteRepository mensajes;

    public record Intercambio(Conversacion conversacion, MensajeAsistente mensajeUsuario, MensajeAsistente respuesta) {
    }

    /**
     * @param conversacion existente y propia, o null para crear una
     */
    @Transactional
    public Intercambio guardar(Conversacion conversacion, Integer idUsuario, Integer idEmprendimiento, String mensaje,
                               ResultadoIa<String> resultado, Instant enviado, Instant respondido) {
        Conversacion destino = conversacion;
        if (destino == null) {
            destino = new Conversacion();
            destino.setIdUsuario(idUsuario);
            destino.setIdEmprendimiento(idEmprendimiento);
            destino.setTitulo(Conversacion.tituloDe(mensaje));
            destino.setFechaCreacion(enviado);
        }
        destino.setFechaActualizacion(respondido);
        destino = conversaciones.save(destino);
        MensajeAsistente delUsuario = mensajes.save(MensajeAsistente.de(destino.getId(), RolMensajeIa.USUARIO, mensaje,
                null, false, enviado));
        MensajeAsistente respuesta = mensajes.save(MensajeAsistente.de(destino.getId(), RolMensajeIa.ASISTENTE,
                resultado.contenido(), resultado.origen() == null ? OrigenRespuestaIa.PLANTILLA : resultado.origen(),
                resultado.degradado(), respondido));
        return new Intercambio(destino, delUsuario, respuesta);
    }
}
