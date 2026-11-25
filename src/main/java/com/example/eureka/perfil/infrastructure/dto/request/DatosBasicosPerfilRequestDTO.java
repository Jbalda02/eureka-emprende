package com.example.eureka.perfil.infrastructure.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Cuerpo del endpoint heredado PUT /v1/usuarios/{id}: los mismos campos que enviaba el frontend, ahora
 * validados (RF-03). Ignora los demás campos del antiguo UsuarioPerfilDTO (id, activo, nombreRol...)
 * para no romper a quien los envíe.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class DatosBasicosPerfilRequestDTO {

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
}
