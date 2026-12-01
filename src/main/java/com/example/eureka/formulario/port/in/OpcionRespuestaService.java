package com.example.eureka.formulario.port.in;

import com.example.eureka.autoevaluacion.infrastructure.dto.RespuestaResponseDTO;
import com.example.eureka.formulario.domain.model.Opciones;
import com.example.eureka.autoevaluacion.domain.model.Respuesta;
import com.example.eureka.formulario.infrastructure.dto.response.OpcionRespuestaDTO;
import com.example.eureka.formulario.infrastructure.dto.response.OpcionRespuestaRequestDTO;
import com.example.eureka.shared.util.CustomUserDetails;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface OpcionRespuestaService {


    Page<OpcionRespuestaDTO> findAllByRespuesta(Respuesta respuesta, Pageable pageable);

    /**
     * Guarda una valoración (pública, con o sin QR) o, con sesión del dueño o de un ADMINISTRADOR, una
     * autoevaluación o respuestas sobre una cabecera existente. Reglas en docs/api/qr.md.
     *
     * @param usuario sesión actual; {@code null} para un visitante
     * @param ip      dirección del cliente, para el límite de frecuencia de la valoración pública (429)
     */
    List<OpcionRespuestaDTO> save(List<OpcionRespuestaRequestDTO> opcionRespuesta, CustomUserDetails usuario, String ip);

    }
