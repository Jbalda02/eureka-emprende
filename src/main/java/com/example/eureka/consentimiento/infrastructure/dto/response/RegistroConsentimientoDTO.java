package com.example.eureka.consentimiento.infrastructure.dto.response;

import com.example.eureka.consentimiento.domain.model.AlcanceConsentimiento;
import com.example.eureka.consentimiento.domain.model.ConsentimientoIa;
import com.example.eureka.consentimiento.domain.model.ResultadoConsentimiento;

import java.time.Instant;
import java.util.List;

/** Un registro del historial de consentimiento */
public record RegistroConsentimientoDTO(Long id, Integer idUsuario, String version,
                                        List<AlcanceConsentimiento> alcance, ResultadoConsentimiento resultado,
                                        Instant fechaDecision) {

    public static RegistroConsentimientoDTO de(ConsentimientoIa registro) {
        return new RegistroConsentimientoDTO(registro.getId(), registro.getIdUsuario(), registro.getVersion(),
                registro.alcances(), registro.getResultado(), registro.getFechaDecision());
    }
}
