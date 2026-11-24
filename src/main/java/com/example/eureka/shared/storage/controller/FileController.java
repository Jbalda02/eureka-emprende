package com.example.eureka.shared.storage.controller;


import com.example.eureka.shared.storage.FileStorageService;
import com.example.eureka.shared.storage.SignedUrlService;
import lombok.RequiredArgsConstructor;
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

    @PostMapping("/upload")
    public ResponseEntity<?> uploadFile(@RequestParam("file") MultipartFile file) {
        try {
            String fileUrl = fileStorageService.uploadFile(file);

            Map<String, String> response = new HashMap<>();
            response.put("url", fileUrl);
            response.put("message", "Archivo subido exitosamente");

            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException | IOException e) {
            return ResponseEntity.badRequest().body("Error al subir archivo: " + e.getMessage());
        }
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
                                          @RequestParam(defaultValue = "15") long minutes) {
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

    @DeleteMapping("/{fileName}")
    public ResponseEntity<?> deleteFile(@PathVariable String fileName) {
        fileStorageService.deleteFile(fileName);
        return ResponseEntity.ok("Archivo eliminado exitosamente");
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
