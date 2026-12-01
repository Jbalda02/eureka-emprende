package com.example.eureka.asistente.port.in;

import com.example.eureka.asistente.infrastructure.dto.request.EnviarMensajeRequestDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.ConversacionDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.ConversacionDetalleDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.PreguntaSugeridaDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.RespuestaChatDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.UsoDTO;

import java.util.List;

/**
 * Asistente conversacional (RF-18 a RF-22). Siempre opera sobre el usuario del token: conversaciones y
 * emprendimientos ajenos dan 403 (RF-19, RNF-03). Contrato: docs/api/asistente.md.
 */
public interface AsistenteService {

    /**
     * @throws com.example.eureka.consentimiento.domain.exception.ConsentimientoRequeridoException 403
     * @throws com.example.eureka.shared.exception.BusinessException 429 LIMITE_ASISTENTE_ALCANZADO (RF-21)
     */
    RespuestaChatDTO enviar(Integer idUsuario, EnviarMensajeRequestDTO datos);

    List<ConversacionDTO> conversaciones(Integer idUsuario);

    ConversacionDetalleDTO mensajes(Integer idUsuario, Long idConversacion);

    List<PreguntaSugeridaDTO> preguntasSugeridas();

    UsoDTO uso(Integer idUsuario);
}
