package com.example.eureka.auth.infrastructure.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RestablecerContrasenaDTO {

    @ToString.Exclude
    @NotBlank(message = "El token es obligatorio")
    @Size(max = 200, message = "El token no es válido")
    private String token;

    /** Las reglas de fortaleza las valida el servicio (PoliticaContrasena) */
    @ToString.Exclude
    @NotBlank(message = "La nueva contraseña es obligatoria")
    private String nuevaContrasena;
}
