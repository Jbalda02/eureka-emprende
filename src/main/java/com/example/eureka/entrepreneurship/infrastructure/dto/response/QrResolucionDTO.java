package com.example.eureka.entrepreneurship.infrastructure.dto.response;

/**
 * Emprendimiento al que pertenece un QR escaneado, con el formulario de valoración que le corresponde
 * ({@code EVALUACION_SERVICIO} o {@code EVALUACION_PRODUCTO}, T4.3) y su nombre comercial
 */
public record QrResolucionDTO(Integer idEmprendimiento, String tipoFormulario, String nombreComercial) {
}
