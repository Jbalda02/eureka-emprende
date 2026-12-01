package com.example.eureka.roadmap.infrastructure.dto.request;

import com.example.eureka.roadmap.domain.model.Retroalimentacion;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Retroalimentación sobre una tarea (RF-17). {@code valor} null quita la marca */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RetroalimentacionRequestDTO {

    private Retroalimentacion valor;
}
