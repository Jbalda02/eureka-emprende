package com.example.eureka.perfil.infrastructure.dto.response;

import com.example.eureka.shared.enums.Genero;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Respuesta de GET y PUT /v1/usuarios/perfil (RF-01, RF-02, RF-03). Los diez primeros campos son los
 * del antiguo UsuarioPerfilDTO, sin cambios. Nunca incluye la contraseña ni las claves internas de los
 * archivos (RNF-17).
 */
@Data
public class PerfilUsuarioResponseDTO {

    private Integer id;
    private String nombre;
    private String apellido;
    private Genero genero;
    private String correo;
    private LocalDateTime fechaRegistro;
    private LocalDateTime fechaNacimiento;
    private Boolean activo;
    private String nombreRol;
    private Integer idRol;

    private String fotoUrl;
    private String fotoMiniaturaUrl;
    private Instant fotoActualizada;
    private Instant fotoUrlExpiraEn;

    /** Solo para EMPRENDEDOR; null para otros roles */
    private PerfilEmprendedorDTO perfilEmprendedor;

    /** Solo en el PUT y solo si cambió el correo: el token anterior deja de valer */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String jwtToken;
}
