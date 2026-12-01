package com.example.eureka.asistente.infrastructure.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Mensaje al asistente (docs/api/asistente.md, sección 1) */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EnviarMensajeRequestDTO {

    public static final int LARGO_MAXIMO = 1000;

    @NotBlank(message = "El mensaje es obligatorio")
    @Size(max = LARGO_MAXIMO, message = "El mensaje admite hasta 1000 caracteres")
    private String mensaje;

    /** Conversación propia a continuar; null crea una nueva */
    private Long idConversacion;

    /** Emprendimiento propio en foco; null para todos */
    private Integer idEmprendimiento;
}
