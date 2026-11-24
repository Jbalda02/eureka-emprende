package com.example.eureka.shared.storage.port;

import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.Optional;

/**
 * Puerto de almacenamiento independiente del proveedor (RF-23).
 * Ningún módulo de dominio debe conocer el adaptador concreto.
 */
public interface StoragePort {

    /**
     * Guardar contenido bajo la clave indicada (reemplaza si ya existe)
     */
    void store(String key, InputStream content, long size, String contentType) throws IOException;

    /**
     * Obtener el contenido para servirlo; vacío si la clave no existe
     */
    Optional<Resource> load(String key);

    /**
     * Eliminar el archivo; no falla si no existe
     */
    void delete(String key);

    boolean exists(String key);

    /**
     * URL pública permanente del archivo
     */
    String getPublicUrl(String key);

    /**
     * URL firmada de vigencia limitada para archivos privados (RF-25, RNF-18)
     */
    String getSignedUrl(String key, Duration ttl);
}
