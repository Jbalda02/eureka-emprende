package com.example.eureka.roadmap.infrastructure.dto.request;

import com.example.eureka.roadmap.domain.model.EstadoTarea;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Marcar o desmarcar una tarea MANUAL (docs/api/roadmap.md, sección 5) */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CambiarEstadoTareaRequestDTO {

    @NotNull(message = "El estado es obligatorio (COMPLETADA o PENDIENTE)")
    private EstadoTarea estado;
}
