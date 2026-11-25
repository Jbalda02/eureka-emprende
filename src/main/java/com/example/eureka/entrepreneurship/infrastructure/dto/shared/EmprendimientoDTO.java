package com.example.eureka.entrepreneurship.infrastructure.dto.shared;

import com.example.eureka.shared.validation.RegistroPublico;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Las restricciones del grupo {@link RegistroPublico} solo se aplican al validar el registro
 * (son los datos que necesita el borrador del emprendimiento); los demás endpoints no cambian.
 */
@Data
public class EmprendimientoDTO {

    private Integer id;

    private String correoComercial;

    private String correoUees;

    private String identificacion;

    private String parienteDirecto;

    @NotBlank(groups = RegistroPublico.class, message = "El nombre comercial del emprendimiento es obligatorio")
    private String nombreComercialEmprendimiento;

    @NotNull(groups = RegistroPublico.class, message = "La fecha de creación del emprendimiento es obligatoria")
    private LocalDateTime fechaCreacion;

    @NotNull(groups = RegistroPublico.class, message = "La ciudad del emprendimiento es obligatoria")
    private Integer ciudad;

    private Integer provinia;

    @NotNull(groups = RegistroPublico.class, message = "El estado del emprendimiento es obligatorio")
    private Boolean estadoEmpredimiento;

    @NotNull(groups = RegistroPublico.class, message = "El tipo de emprendimiento es obligatorio")
    private Integer tipoEmprendimientoId;

    private String tipoEmprendimiento;

    private Boolean datosPublicos;

    private Integer tipoPersonaJuridicaId;


}
