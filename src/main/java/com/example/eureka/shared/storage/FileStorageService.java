package com.example.eureka.shared.storage;

import com.example.eureka.shared.storage.port.StoragePort;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Valida y nombra los archivos antes de delegar en el puerto de almacenamiento (RF-23).
 */
@Service
@RequiredArgsConstructor
public class FileStorageService {

    private static final Pattern DATA_URL = Pattern.compile("^data:([a-zA-Z0-9.+-]+/[a-zA-Z0-9.+-]+)(;[^,]*)?;base64,");

    private final StoragePort storagePort;

    // Límites configurables
    @Value("${upload.max-file-size-mb:500}") // 500MB por defecto
    private long maxFileSizeMB;

    /**
     * Subir archivo y obtener URL pública permanente
     */
    public String uploadFile(MultipartFile file) throws IOException {
        // Rechazar archivos vacíos (RNF-06)
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("El archivo está vacío");
        }

        String contentType = file.getContentType();
        validate(contentType, file.getSize());

        // Generar nombre único para el archivo
        String fileName = generateFileName(file.getOriginalFilename());

        try (InputStream content = file.getInputStream()) {
            storagePort.store(fileName, content, file.getSize(), contentType);
        }

        return getPermanentUrl(fileName);
    }

    /**
     * Guardar como archivo una imagen o video recibido en base64 ("data:image/jpeg;base64,...")
     * y devolver su URL pública. El frontend envía así las imágenes nuevas al editar un emprendimiento.
     */
    public String storeDataUrl(String dataUrl) throws IOException {
        Matcher matcher = DATA_URL.matcher(dataUrl == null ? "" : dataUrl);
        if (!matcher.find()) {
            throw new IllegalArgumentException("El contenido no es una imagen en base64 válida");
        }
        String contentType = matcher.group(1).toLowerCase();
        byte[] content;
        try {
            content = Base64.getMimeDecoder().decode(dataUrl.substring(matcher.end()));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("El contenido base64 está dañado", e);
        }
        if (content.length == 0) {
            throw new IllegalArgumentException("El archivo está vacío");
        }
        validate(contentType, content.length);

        String fileName = UUID.randomUUID() + extensionFor(contentType);
        storagePort.store(fileName, new ByteArrayInputStream(content), content.length, contentType);
        return getPermanentUrl(fileName);
    }

    public static boolean isDataUrl(String url) {
        return url != null && url.startsWith("data:");
    }

    /**
     * Guardar un archivo PRIVADO (por ejemplo, una foto de perfil, dato personal) y devolver su clave.
     * Su clave empieza con {@link #PREFIJO_PRIVADO}: la ruta pública /api/files/view no lo sirve y solo se
     * accede por URL firmada de vigencia limitada (RNF-18)
     */
    public String guardarPrivado(byte[] contenido, String contentType) throws IOException {
        if (contenido == null || contenido.length == 0) {
            throw new IllegalArgumentException("El archivo está vacío");
        }
        validate(contentType, contenido.length);
        String clave = PREFIJO_PRIVADO + UUID.randomUUID() + extensionFor(contentType.toLowerCase());
        storagePort.store(clave, new ByteArrayInputStream(contenido), contenido.length, contentType);
        return clave;
    }

    /** Prefijo de las claves de archivos privados, que solo se sirven por URL firmada */
    public static final String PREFIJO_PRIVADO = "privado-";

    /**
     * Sin distinguir mayúsculas: en Windows (y en otros sistemas de archivos que no las distinguen)
     * "PRIVADO-x.jpg" abre el mismo archivo que "privado-x.jpg" y no debe escapar del control
     */
    public static boolean esClavePrivada(String clave) {
        return clave != null && clave.trim().regionMatches(true, 0, PREFIJO_PRIVADO, 0, PREFIJO_PRIVADO.length());
    }

    private void validate(String contentType, long size) {
        // Validar tamaño
        long maxSizeBytes = maxFileSizeMB * 1024 * 1024;
        if (size > maxSizeBytes) {
            throw new IllegalArgumentException(
                    "Archivo muy grande. Máximo permitido: " + maxFileSizeMB + "MB. " +
                            "Tamaño del archivo: " + (size / 1024 / 1024) + "MB"
            );
        }

        // Validar tipo de archivo
        if (!isValidFileType(contentType)) {
            throw new IllegalArgumentException(
                    "Tipo de archivo no permitido. Solo se aceptan imágenes, videos y PDFs. " +
                            "Tipo recibido: " + contentType
            );
        }

        // Validar tamaño específico según tipo
        validateFileSizeByType(contentType, size);
    }

    /**
     * Obtener URL pública permanente (sin expiración)
     */
    public String getPermanentUrl(String fileName) {
        return storagePort.getPublicUrl(fileName);
    }

    /**
     * Obtener URL firmada de vigencia limitada (máximo 15 minutos, RNF-18)
     */
    public String getSignedUrl(String fileName, Duration ttl) {
        return storagePort.getSignedUrl(fileName, ttl);
    }

    /**
     * Obtener el contenido del archivo para servirlo
     */
    public Optional<Resource> loadFile(String fileName) {
        return storagePort.load(fileName);
    }

    /**
     * Eliminar archivo
     */
    public void deleteFile(String fileName) {
        storagePort.delete(fileName);
    }

    /**
     * Validar tipo de archivo
     */
    private boolean isValidFileType(String contentType) {
        if (contentType == null) return false;

        return contentType.startsWith("image/") ||
                contentType.startsWith("video/") ||
                contentType.equals("application/pdf");
    }

    /**
     * Validar tamaño según tipo de archivo
     */
    private void validateFileSizeByType(String contentType, long size) {
        long fileSizeMB = size / 1024 / 1024;

        if (contentType != null && contentType.startsWith("image/")) {
            // Imágenes: máximo 10MB
            if (size > 10 * 1024 * 1024) {
                throw new IllegalArgumentException(
                        "Imagen muy grande. Máximo 10MB. Tamaño actual: " + fileSizeMB + "MB"
                );
            }
        } else if (contentType != null && contentType.startsWith("video/")) {
            // Videos: máximo definido en configuración
            if (size > maxFileSizeMB * 1024 * 1024) {
                throw new IllegalArgumentException(
                        "Video muy grande. Máximo " + maxFileSizeMB + "MB. Tamaño actual: " + fileSizeMB + "MB"
                );
            }
        }
    }

    /**
     * Generar nombre único para el archivo
     */
    private String generateFileName(String originalFilename) {
        String extension = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(originalFilename.lastIndexOf("."));
        }
        // Sanitizar el nombre del archivo
        extension = extension.toLowerCase().replaceAll("[^a-z0-9.]", "");
        return UUID.randomUUID().toString() + extension;
    }

    private static String extensionFor(String contentType) {
        return switch (contentType) {
            case "image/jpeg", "image/jpg", "image/pjpeg" -> ".jpg";
            case "image/svg+xml" -> ".svg";
            case "video/quicktime" -> ".mov";
            case "application/pdf" -> ".pdf";
            default -> "." + contentType.substring(contentType.indexOf('/') + 1).replaceAll("[^a-z0-9]", "");
        };
    }

    /**
     * Obtener información del archivo
     */
    public FileInfo getFileInfo(MultipartFile file) {
        return FileInfo.builder()
                .originalName(file.getOriginalFilename())
                .contentType(file.getContentType())
                .size(file.getSize())
                .sizeMB(file.getSize() / 1024.0 / 1024.0)
                .build();
    }

    /**
     * Clase para información del archivo
     */
    @lombok.Builder
    @lombok.Data
    public static class FileInfo {
        private String originalName;
        private String contentType;
        private long size;
        private double sizeMB;
    }
}
