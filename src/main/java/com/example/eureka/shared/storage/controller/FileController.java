package com.example.eureka.shared.storage.controller;


import com.example.eureka.shared.storage.FileStorageService;
import com.example.eureka.shared.storage.SignedUrlService;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private final FileStorageService fileStorageService;
    private final SignedUrlService signedUrlService;

    /**
     * Las validaciones (archivo vacío, tipo o tamaño) responden 400 con el cuerpo uniforme y un error
     * de disco 500 genérico (antes: 400 con el texto "Error al subir archivo: " + mensaje interno)
     */
    @PostMapping("/upload")
    public ResponseEntity<?> uploadFile(@RequestParam("file") MultipartFile file) throws IOException {
        String fileUrl = fileStorageService.uploadFile(file);

        Map<String, String> response = new HashMap<>();
        response.put("url", fileUrl);
        response.put("message", "Archivo subido exitosamente");

        return ResponseEntity.ok(response);
    }

    @GetMapping("/url/{fileName}")
    public ResponseEntity<?> getFileUrl(@PathVariable String fileName) {
        String fileUrl = fileStorageService.getPermanentUrl(fileName);

        Map<String, String> response = new HashMap<>();
        response.put("url", fileUrl);

        return ResponseEntity.ok(response);
    }

    /**
     * Generar una URL firmada de vigencia limitada (máximo 15 minutos)
     */
    @GetMapping("/signed-url/{fileName}")
    public ResponseEntity<?> getSignedUrl(@PathVariable String fileName,
                                          @RequestParam(defaultValue = "15") long minutes,
                                          Authentication authentication) {
        // Los archivos privados (fotos de perfil) solo los firma el servicio dueño del dato, no cualquiera
        if (FileStorageService.esClavePrivada(fileName) && !esAdministrador(authentication)) {
            throw new AccesoDenegadoException("No tienes permiso para acceder a este archivo");
        }
        String fileUrl = fileStorageService.getSignedUrl(fileName, Duration.ofMinutes(minutes));

        Map<String, String> response = new HashMap<>();
        response.put("url", fileUrl);

        return ResponseEntity.ok(response);
    }

    /**
     * Servir un archivo público (imágenes de emprendimientos, eventos, blog y categorías)
     */
    @GetMapping("/view/{fileName}")
    public ResponseEntity<Resource> viewFile(@PathVariable String fileName) {
        // Los privados (fotos de perfil, RF-01) solo se sirven por URL firmada: aquí "no existen"
        if (FileStorageService.esClavePrivada(fileName)) {
            return ResponseEntity.notFound().build();
        }
        return serve(fileName, CacheControl.maxAge(Duration.ofDays(30)).cachePublic());
    }

    /**
     * Servir un archivo privado sólo si la firma es válida y no ha expirado (RF-25, RNF-18)
     */
    @GetMapping("/signed/{fileName}")
    public ResponseEntity<Resource> viewSignedFile(@PathVariable String fileName,
                                                   @RequestParam long expires,
                                                   @RequestParam String signature) {
        if (!signedUrlService.isValid(fileName, expires, signature)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return serve(fileName, CacheControl.noStore());
    }

    /** Borrar cualquier archivo: solo ADMINISTRADOR (antes, cualquier sesión, RNF-03) */
    @DeleteMapping("/{fileName}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<?> deleteFile(@PathVariable String fileName) {
        fileStorageService.deleteFile(fileName);
        return ResponseEntity.ok("Archivo eliminado exitosamente");
    }

    private static boolean esAdministrador(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
    }

    private ResponseEntity<Resource> serve(String fileName, CacheControl cacheControl) {
        return fileStorageService.loadFile(fileName)
                .map(resource -> ResponseEntity.ok()
                        .contentType(MediaTypeFactory.getMediaType(fileName)
                                .orElse(MediaType.APPLICATION_OCTET_STREAM))
                        .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                        .header("X-Content-Type-Options", "nosniff")
                        .cacheControl(cacheControl)
                        .body(resource))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
