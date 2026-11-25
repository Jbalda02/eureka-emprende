package com.example.eureka.entrepreneurship.infrastructure.controller;

import com.example.eureka.entrepreneurship.aplication.service.EmprendimientoQrService;
import com.example.eureka.shared.util.CustomUserDetails;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/v1/qr")
public class EmprendimientoQrController {

    private final EmprendimientoQrService qrService;

    public EmprendimientoQrController(EmprendimientoQrService qrService) {
        this.qrService = qrService;
    }

    @GetMapping("/emprendimiento/{emprendimientoId}")
    public ResponseEntity<Map<String, String>> obtener(@PathVariable Integer emprendimientoId) {
        return ResponseEntity.ok(Map.of("token", qrService.obtenerToken(emprendimientoId)));
    }

    @GetMapping("/{token}")
    public ResponseEntity<Map<String, Integer>> resolver(@PathVariable String token) {
        return ResponseEntity.ok(Map.of("idEmprendimiento", qrService.resolverToken(token)));
    }

    @PostMapping("/emprendimiento/{emprendimientoId}/regenerar")
    public ResponseEntity<Map<String, String>> regenerar(@PathVariable Integer emprendimientoId,
                                                          @AuthenticationPrincipal CustomUserDetails usuario) {
        return ResponseEntity.ok(Map.of("token", qrService.regenerar(emprendimientoId, usuario.getUsuario().getId())));
    }
}
