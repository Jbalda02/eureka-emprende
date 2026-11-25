package com.example.eureka.perfil.application.service;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.auth.port.out.IUserRepository;
import com.example.eureka.perfil.infrastructure.dto.response.FotoPerfilDTO;
import com.example.eureka.perfil.port.in.FotoPerfilService;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.logging.RegistroOperacion;
import com.example.eureka.shared.storage.FileStorageService;
import com.example.eureka.shared.storage.SignedUrlService;
import com.example.eureka.shared.storage.imagen.ProcesadorImagen;
import com.example.eureka.shared.storage.imagen.ProcesadorImagen.ImagenProcesada;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Set;

/**
 * Foto de perfil (RF-01). Orden para no dejar archivos huérfanos (ni perder la foto anterior si algo
 * falla):
 * <ol>
 *   <li>Validar y procesar la imagen en memoria (nada se escribe si es inválida).</li>
 *   <li>Guardar la foto y la miniatura nuevas; si falla la segunda, se borra la primera.</li>
 *   <li>Guardar las claves en la base; si falla, se borran los dos archivos nuevos y la foto anterior
 *       queda intacta.</li>
 *   <li>Solo entonces borrar los archivos anteriores. Si ese borrado falla, se registra en el log con
 *       las claves para limpiarlas (la operación del usuario ya terminó bien).</li>
 * </ol>
 * No es {@code @Transactional} a propósito: la base se confirma en el paso 3, antes de tocar los
 * archivos anteriores.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FotoPerfilServiceImpl implements FotoPerfilService {

    /** Entregable 04, Caso 2: de 1 byte a 10 240 KB (10 MB) inclusive */
    public static final long TAMANO_MAXIMO_BYTES = 10L * 1024 * 1024;
    static final Duration VIGENCIA_URL = SignedUrlService.MAX_TTL;
    static final String MENSAJE_VACIA = "La foto está vacía";
    static final String MENSAJE_GRANDE = "La foto supera el tamaño máximo de 10 MB";
    static final String MENSAJE_TIPO = "La foto debe ser una imagen JPEG o PNG válida";

    private static final Set<String> TIPOS_PERMITIDOS = Set.of("image/jpeg", "image/jpg", "image/pjpeg", "image/png");
    private static final String MODULO = "perfil";

    private final IUserRepository usuarios;
    private final FileStorageService almacenamiento;
    private final ProcesadorImagen procesador;
    private final Clock clock;

    @Override
    public FotoPerfilDTO cargar(Integer idUsuario, MultipartFile archivo) {
        try {
            validarArchivo(archivo);
            Usuarios usuario = usuario(idUsuario);
            ImagenProcesada imagen = procesador.procesarFotoPerfil(leer(archivo));

            String claveFoto = guardar(imagen.foto(), imagen.contentType());
            String claveMiniatura;
            try {
                claveMiniatura = guardar(imagen.miniatura(), imagen.contentType());
            } catch (RuntimeException e) {
                borrarSinFallar(claveFoto, idUsuario);
                throw e;
            }

            String fotoAnterior = usuario.getFotoPerfil();
            String miniaturaAnterior = usuario.getFotoMiniatura();
            usuario.setFotoPerfil(claveFoto);
            usuario.setFotoMiniatura(claveMiniatura);
            usuario.setFechaActualizacionFoto(Instant.now(clock));
            try {
                usuario = usuarios.save(usuario);
            } catch (RuntimeException e) {
                borrarSinFallar(claveFoto, idUsuario);
                borrarSinFallar(claveMiniatura, idUsuario);
                throw e;
            }

            borrarSinFallar(fotoAnterior, idUsuario);
            borrarSinFallar(miniaturaAnterior, idUsuario);
            RegistroOperacion.info(log, MODULO, fotoAnterior == null ? "cargar_foto" : "reemplazar_foto", "exito",
                    idUsuario);
            return urlsDe(usuario);
        } catch (BusinessException e) {
            RegistroOperacion.warn(log, MODULO, "cargar_foto", "rechazado", idUsuario);
            throw e;
        } catch (RuntimeException e) {
            RegistroOperacion.error(log, MODULO, "cargar_foto", "error", idUsuario, e);
            throw e;
        }
    }

    @Override
    public void eliminar(Integer idUsuario) {
        Usuarios usuario = usuario(idUsuario);
        String foto = usuario.getFotoPerfil();
        String miniatura = usuario.getFotoMiniatura();
        if (foto == null && miniatura == null) {
            RegistroOperacion.info(log, MODULO, "eliminar_foto", "sin_foto", idUsuario);
            return;
        }
        usuario.setFotoPerfil(null);
        usuario.setFotoMiniatura(null);
        usuario.setFechaActualizacionFoto(null);
        usuarios.save(usuario);
        borrarSinFallar(foto, idUsuario);
        borrarSinFallar(miniatura, idUsuario);
        RegistroOperacion.info(log, MODULO, "eliminar_foto", "exito", idUsuario);
    }

    @Override
    public FotoPerfilDTO obtener(Integer idUsuario) {
        return urlsDe(usuario(idUsuario));
    }

    @Override
    public FotoPerfilDTO urlsDe(Usuarios usuario) {
        if (usuario == null || usuario.getFotoPerfil() == null) {
            return FotoPerfilDTO.sinFoto();
        }
        String miniatura = usuario.getFotoMiniatura() == null ? usuario.getFotoPerfil() : usuario.getFotoMiniatura();
        Instant expira = Instant.now(clock).plus(VIGENCIA_URL).truncatedTo(ChronoUnit.SECONDS);
        return new FotoPerfilDTO(
                almacenamiento.getSignedUrl(usuario.getFotoPerfil(), VIGENCIA_URL),
                almacenamiento.getSignedUrl(miniatura, VIGENCIA_URL),
                usuario.getFechaActualizacionFoto(),
                expira);
    }

    // ---------------------------------------------------------------- utilidades

    private static void validarArchivo(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty() || archivo.getSize() <= 0) {
            throw new BusinessException(MENSAJE_VACIA);
        }
        if (archivo.getSize() > TAMANO_MAXIMO_BYTES) {
            throw new BusinessException(HttpStatus.PAYLOAD_TOO_LARGE, CodigoError.ARCHIVO_DEMASIADO_GRANDE, MENSAJE_GRANDE);
        }
        String tipo = archivo.getContentType() == null ? "" : archivo.getContentType().toLowerCase(Locale.ROOT).trim();
        if (!TIPOS_PERMITIDOS.contains(tipo)) {
            throw new BusinessException(MENSAJE_TIPO);
        }
    }

    private Usuarios usuario(Integer idUsuario) {
        if (idUsuario == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
        return usuarios.findById(idUsuario).orElseThrow(() -> new NoAutenticadoException("Usuario no autenticado"));
    }

    private static byte[] leer(MultipartFile archivo) {
        try {
            return archivo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer la foto recibida", e);
        }
    }

    private String guardar(byte[] contenido, String contentType) {
        try {
            return almacenamiento.guardarPrivado(contenido, contentType);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar la foto", e);
        }
    }

    private void borrarSinFallar(String clave, Integer idUsuario) {
        if (clave == null) {
            return;
        }
        try {
            almacenamiento.deleteFile(clave);
        } catch (RuntimeException e) {
            // La operación del usuario ya terminó; queda en el log la clave huérfana para limpiarla
            log.warn("modulo=perfil operacion=borrar_archivo_foto resultado=error userId={} clave={}", idUsuario, clave, e);
        }
    }
}
