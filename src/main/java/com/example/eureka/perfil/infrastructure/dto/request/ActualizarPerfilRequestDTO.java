package com.example.eureka.perfil.infrastructure.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Cuerpo de PUT /v1/usuarios/perfil (RF-03): datos básicos y atributos de emprendedor en una sola
 * llamada. Validado con {@code @Valid} (RF-03, RNF-17): un dato inválido responde 400 DATOS_INVALIDOS.
 * Los límites inferiores de fechas (1900-01-01) los valida {@code ReglasPerfil}.
 */
@Data
public class ActualizarPerfilRequestDTO {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    private String nombre;

    @NotBlank(message = "El apellido es obligatorio")
    @Size(max = 100, message = "El apellido no puede superar los 100 caracteres")
    private String apellido;

    @NotBlank(message = "El género es obligatorio")
    @Pattern(regexp = "(?i)\\s*(masculino|femenino)\\s*", message = "El género debe ser Masculino o Femenino")
    private String genero;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no tiene un formato válido")
    @Size(max = 254, message = "El correo no tiene un formato válido")
    private String correo;

    @NotNull(message = "La fecha de nacimiento es obligatoria")
    @Past(message = "La fecha de nacimiento debe estar en el pasado")
    private LocalDateTime fechaNacimiento;

    // ------------------------------------------------ atributos de emprendedor (RF-02), opcionales

    @Positive(message = "El sector no es válido")
    private Integer sectorId;

    @Positive(message = "La etapa no es válida")
    private Integer etapaId;

    @Positive(message = "El objetivo no es válido")
    private Integer objetivoId;

    @PastOrPresent(message = "La fecha de inicio de actividades no puede ser futura")
    private LocalDate fechaInicioActividades;

    @Min(value = 1, message = "El tamaño del equipo debe ser como mínimo 1")
    @Max(value = 1000, message = "El tamaño del equipo debe ser como máximo 1000")
    private Integer tamanoEquipo;

    @Positive(message = "La ciudad no es válida")
    private Integer ciudadId;

    /** Si trae algún atributo de emprendedor (solo puede enviarlos un EMPRENDEDOR) */
    public boolean tieneAtributosDeEmprendedor() {
        return sectorId != null || etapaId != null || objetivoId != null
                || fechaInicioActividades != null || tamanoEquipo != null || ciudadId != null;
    }
}
