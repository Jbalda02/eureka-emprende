package com.example.eureka.parametros.infrastructure.controller;

import com.example.eureka.entrepreneurship.aplication.service.AccesoEmprendimientos;
import com.example.eureka.parametros.infrastructure.dto.request.ActualizarUmbralRequestDTO;
import com.example.eureka.parametros.infrastructure.dto.response.UmbralAutoevaluacionDTO;
import com.example.eureka.parametros.port.in.ParametrosService;
import com.example.eureka.shared.util.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Parámetros del sistema, solo ADMINISTRADOR (RF-11b, RNF-03). También se exige el rol en la cadena de
 * seguridad, antes de leer el cuerpo. Contrato: docs/api/autoevaluacion.md, sección 3.
 */
@RestController
@RequestMapping("/v1/admin/parametros")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class ParametrosController {

    private final ParametrosService parametrosService;

    @GetMapping("/umbral-autoevaluacion")
    public UmbralAutoevaluacionDTO obtenerUmbral() {
        return parametrosService.obtenerUmbral();
    }

    @PutMapping("/umbral-autoevaluacion")
    public UmbralAutoevaluacionDTO actualizarUmbral(@Valid @RequestBody ActualizarUmbralRequestDTO datos,
                                                    @AuthenticationPrincipal CustomUserDetails usuario) {
        return parametrosService.actualizarUmbral(datos.getUmbral(), AccesoEmprendimientos.idDe(usuario));
    }
}
