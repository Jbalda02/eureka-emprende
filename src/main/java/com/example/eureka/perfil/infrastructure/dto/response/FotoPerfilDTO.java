package com.example.eureka.perfil.infrastructure.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * URLs firmadas de la foto de perfil (RF-01). Vencen en {@code fotoUrlExpiraEn} (15 minutos, RNF-18).
 * Todos los campos son null si el usuario no tiene foto.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FotoPerfilDTO {

    private String fotoUrl;
    private String fotoMiniaturaUrl;
    private Instant fotoActualizada;
    private Instant fotoUrlExpiraEn;

    public static FotoPerfilDTO sinFoto() {
        return new FotoPerfilDTO();
    }
}
