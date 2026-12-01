package com.example.eureka.parametros.infrastructure.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Nuevo umbral de disparo (RF-11b). El rango y el decimal los valida el servicio (UmbralAutoevaluacion) */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActualizarUmbralRequestDTO {

    @NotNull(message = "El umbral es obligatorio")
    private BigDecimal umbral;
}
