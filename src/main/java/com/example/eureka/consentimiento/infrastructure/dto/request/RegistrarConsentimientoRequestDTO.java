package com.example.eureka.consentimiento.infrastructure.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Cuerpo de POST /v1/consentimiento-ia */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RegistrarConsentimientoRequestDTO {

    @NotBlank(message = "La versión es obligatoria")
    @Size(max = 20, message = "La versión no es válida")
    private String version;

    @NotNull(message = "Debes indicar si aceptas o no el consentimiento")
    private Boolean aceptado;
}
