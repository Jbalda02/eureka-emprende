package com.example.eureka.asistente.infrastructure.controller;

import com.example.eureka.asistente.infrastructure.dto.request.EnviarMensajeRequestDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.ConversacionDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.ConversacionDetalleDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.PreguntaSugeridaDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.RespuestaChatDTO;
import com.example.eureka.asistente.infrastructure.dto.response.AsistenteDTOs.UsoDTO;
import com.example.eureka.asistente.port.in.AsistenteService;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.util.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Asistente conversacional (RF-18 a RF-22), solo para EMPRENDEDOR y sobre sus propios datos: el usuario
 * sale del token, nunca de la petición. Contrato: docs/api/asistente.md.
 */
@RestController
@RequestMapping("/v1/asistente")
@RequiredArgsConstructor
@PreAuthorize("hasRole('EMPRENDEDOR')")
public class AsistenteController {

    private final AsistenteService asistenteService;

    @PostMapping("/mensajes")
    public ResponseEntity<RespuestaChatDTO> enviar(@AuthenticationPrincipal CustomUserDetails principal,
                                                   @Valid @RequestBody EnviarMensajeRequestDTO datos) {
        return ResponseEntity.status(HttpStatus.CREATED).body(asistenteService.enviar(idDe(principal), datos));
    }

    @GetMapping("/conversaciones")
    public List<ConversacionDTO> conversaciones(@AuthenticationPrincipal CustomUserDetails principal) {
        return asistenteService.conversaciones(idDe(principal));
    }

    @GetMapping("/conversaciones/{idConversacion}/mensajes")
    public ConversacionDetalleDTO mensajes(@AuthenticationPrincipal CustomUserDetails principal,
                                           @PathVariable Long idConversacion) {
        return asistenteService.mensajes(idDe(principal), idConversacion);
    }

    @GetMapping("/preguntas-sugeridas")
    public List<PreguntaSugeridaDTO> preguntasSugeridas() {
        return asistenteService.preguntasSugeridas();
    }

    @GetMapping("/uso")
    public UsoDTO uso(@AuthenticationPrincipal CustomUserDetails principal) {
        return asistenteService.uso(idDe(principal));
    }

    private static Integer idDe(CustomUserDetails principal) {
        if (principal == null || principal.getUsuario() == null || principal.getUsuario().getId() == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
        return principal.getUsuario().getId();
    }
}
