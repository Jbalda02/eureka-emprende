package com.example.eureka.consentimiento.infrastructure.dto.response;

import com.example.eureka.consentimiento.domain.model.AlcanceConsentimiento;

import java.time.LocalDate;
import java.util.List;

/** Documento vigente del consentimiento para IA */
public record DocumentoConsentimientoDTO(String version, String titulo, String texto,
                                         List<AlcanceConsentimiento> alcance, List<String> datosQueSeEnvian,
                                         List<String> datosQueNuncaSeEnvian, LocalDate fechaPublicacion) {
}
