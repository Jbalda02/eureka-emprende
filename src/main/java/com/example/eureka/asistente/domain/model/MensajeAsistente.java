package com.example.eureka.asistente.domain.model;

import com.example.eureka.ia.domain.model.OrigenRespuestaIa;
import com.example.eureka.ia.domain.model.RolMensajeIa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Un mensaje del usuario o del asistente (RF-20) */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "asistente_mensajes")
public class MensajeAsistente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "id_conversacion", nullable = false)
    private Long idConversacion;

    @Enumerated(EnumType.STRING)
    @Column(name = "rol", nullable = false, length = 20)
    private RolMensajeIa rol;

    @Column(name = "contenido", nullable = false, columnDefinition = "text")
    private String contenido;

    /** IA o PLANTILLA en las respuestas; null en los mensajes del usuario */
    @Enumerated(EnumType.STRING)
    @Column(name = "origen", length = 20)
    private OrigenRespuestaIa origen;

    @Column(name = "degradado", nullable = false)
    private boolean degradado;

    @Column(name = "fecha", nullable = false)
    private Instant fecha;

    public static MensajeAsistente de(Long idConversacion, RolMensajeIa rol, String contenido,
                                      OrigenRespuestaIa origen, boolean degradado, Instant fecha) {
        MensajeAsistente mensaje = new MensajeAsistente();
        mensaje.setIdConversacion(idConversacion);
        mensaje.setRol(rol);
        mensaje.setContenido(contenido);
        mensaje.setOrigen(origen);
        mensaje.setDegradado(degradado);
        mensaje.setFecha(fecha);
        return mensaje;
    }
}
