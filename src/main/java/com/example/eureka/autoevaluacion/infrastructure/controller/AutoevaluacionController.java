package com.example.eureka.autoevaluacion.infrastructure.controller;

import com.example.eureka.autoevaluacion.infrastructure.dto.ListadoAutoevaluacionDTO;
import com.example.eureka.autoevaluacion.infrastructure.dto.RespuestaResponseDTO;
import com.example.eureka.autoevaluacion.port.in.AutoevaluacionService;
import com.example.eureka.autoevaluacion.domain.model.Respuesta;
import com.example.eureka.formulario.infrastructure.dto.response.OpcionRespuestaDTO;
import com.example.eureka.shared.util.PageResponseDTO;
import com.example.eureka.entrepreneurship.aplication.service.AccesoEmprendimientos;
import com.example.eureka.shared.util.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Slf4j
/**
 * Autoevaluaciones de los emprendimientos. RNF-03: el ADMINISTRADOR ve todas y el dueño de un
 * emprendimiento solo las suyas (antes cualquier sesión leía todas)
 */
@RestController
@RequestMapping("/v1/autoevaluacion")
@RequiredArgsConstructor
public class AutoevaluacionController {

    private final AutoevaluacionService autoevaluacionService;

    @GetMapping("/{idAutoevaluacion}/detalle")
    public ResponseEntity<PageResponseDTO<OpcionRespuestaDTO>> obtenerDetalleAutoevaluacion(
            @PathVariable Long idAutoevaluacion,
            @org.springdoc.core.annotations.ParameterObject Pageable pageable,
            @AuthenticationPrincipal CustomUserDetails usuario) {

        Page<OpcionRespuestaDTO> page = autoevaluacionService.obtenerDetalleAutoevaluacion(idAutoevaluacion,
                AccesoEmprendimientos.idDe(usuario), AccesoEmprendimientos.esAdministrador(usuario), pageable);
        return ResponseEntity.ok(PageResponseDTO.fromPage(page));
    }

    /** RF-08: resultado por dimensión, etapa y brechas (solo lectura; dueño o ADMINISTRADOR) */
    @GetMapping("/{idAutoevaluacion}/resultado")
    public com.example.eureka.autoevaluacion.infrastructure.dto.ResultadoAutoevaluacionDTO obtenerResultado(
            @PathVariable Integer idAutoevaluacion,
            @AuthenticationPrincipal CustomUserDetails usuario) {
        return autoevaluacionService.obtenerResultado(idAutoevaluacion, AccesoEmprendimientos.idDe(usuario),
                AccesoEmprendimientos.esAdministrador(usuario));
    }

    @GetMapping
    public ResponseEntity<PageResponseDTO<ListadoAutoevaluacionDTO>> listarAutoevaluaciones(
            @org.springdoc.core.annotations.ParameterObject Pageable pageable,
            @AuthenticationPrincipal CustomUserDetails usuario) {

        // RNF-03: el ADMINISTRADOR ve todas; cualquier otro rol, solo las de sus emprendimientos
        Integer idUsuario = AccesoEmprendimientos.idDe(usuario);
        Page<ListadoAutoevaluacionDTO> page = AccesoEmprendimientos.esAdministrador(usuario)
                ? autoevaluacionService.listarAutoevaluaciones(pageable)
                : autoevaluacionService.listarAutoevaluacionesDeUsuario(idUsuario, pageable);
        return ResponseEntity.ok(PageResponseDTO.fromPage(page));
    }

}
