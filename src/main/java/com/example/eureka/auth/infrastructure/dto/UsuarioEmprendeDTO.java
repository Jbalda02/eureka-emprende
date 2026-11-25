package com.example.eureka.auth.infrastructure.dto;

import com.example.eureka.entrepreneurship.infrastructure.dto.shared.EmprendimientoDTO;
import com.example.eureka.shared.validation.RegistroPublico;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.ConvertGroup;
import jakarta.validation.groups.Default;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Cuerpo de POST /v1/auth/register. Se valida con {@code @Valid}: si falta un dato obligatorio
 * responde 400 DATOS_INVALIDOS (antes, 500).
 */
@Data
public class UsuarioEmprendeDTO {

    //datos usuario parte 1
    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    private String nombre;
    @NotBlank(message = "El apellido es obligatorio")
    @Size(max = 100, message = "El apellido no puede superar los 100 caracteres")
    private String apellido;
    /** La columna usuarios.fecha_nacimiento no admite nulos: sin ella el registro fallaba con 500 */
    @NotNull(message = "La fecha de nacimiento es obligatoria")
    @Past(message = "La fecha de nacimiento debe estar en el pasado")
    private LocalDateTime fechaNacimiento;
    @NotBlank(message = "El género es obligatorio")
    @Pattern(regexp = "(?i)\\s*(masculino|femenino)\\s*", message = "El género debe ser Masculino o Femenino")
    private String genero;
    @NotBlank(message = "La contraseña es obligatoria")
    private String contrasena;

    //datos usuario parte 2
    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no tiene un formato válido")
    @Size(max = 254, message = "El correo no tiene un formato válido")
    private String correo;
    private String correoUees;
    private String identificacion;
    private Boolean parienteDirecto;

    /**
     * Se IGNORA: el registro público siempre crea un EMPRENDEDOR. Se conserva el campo porque el
     * frontend lo envía (con 2)
     */
    private Integer idRol;

    private String nombrePariente;

    private String areaPariente;

    private String carrera;

    private LocalDateTime fechaGraduacion;

    private String anioEstudio;

    private String semestre;

    @NotNull(message = "Los datos del emprendimiento son obligatorios")
    @Valid
    @ConvertGroup(from = Default.class, to = RegistroPublico.class)
    private EmprendimientoDTO emprendimiento;
}
