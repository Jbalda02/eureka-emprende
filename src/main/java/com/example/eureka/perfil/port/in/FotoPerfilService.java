package com.example.eureka.perfil.port.in;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.perfil.infrastructure.dto.response.FotoPerfilDTO;
import org.springframework.web.multipart.MultipartFile;

/**
 * Foto de perfil del usuario autenticado (RF-01). Al reemplazarla o borrarla no quedan archivos
 * huérfanos en el almacenamiento.
 */
public interface FotoPerfilService {

    /** Cargar o reemplazar la foto: valida, genera la miniatura y borra la anterior */
    FotoPerfilDTO cargar(Integer idUsuario, MultipartFile archivo);

    /** Borrar la foto y su miniatura; no falla si no había foto */
    void eliminar(Integer idUsuario);

    FotoPerfilDTO obtener(Integer idUsuario);

    /** URLs firmadas nuevas de la foto de un usuario ya cargado (perfil, emprendimiento publicado) */
    FotoPerfilDTO urlsDe(Usuarios usuario);
}
