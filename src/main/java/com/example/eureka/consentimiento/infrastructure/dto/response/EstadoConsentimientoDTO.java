package com.example.eureka.consentimiento.infrastructure.dto.response;

import com.example.eureka.consentimiento.domain.model.AlcanceConsentimiento;
import com.example.eureka.consentimiento.domain.model.EstadoConsentimiento;

import java.time.Instant;
import java.util.List;

/** Estado del consentimiento del usuario respecto de la versión actual */
public record EstadoConsentimientoDTO(boolean vigente, EstadoConsentimiento estado, boolean requiereDecision,
                                      String versionActual, String versionRegistrada,
                                      List<AlcanceConsentimiento> alcance, Instant fechaDecision) {
}
