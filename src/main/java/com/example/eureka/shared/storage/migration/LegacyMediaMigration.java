package com.example.eureka.shared.storage.migration;

import com.example.eureka.shared.storage.FileStorageService;
import com.example.eureka.shared.storage.port.StoragePort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaTypeFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Migra al almacenamiento local la multimedia heredada de la versión 1 (RF-26, RF-28).
 * <ol>
 *   <li>Copia las imágenes de stock de {@code assets/stock} al almacenamiento si aún no están.</li>
 *   <li>Reescribe las URLs de S3 de la tabla multimedia a URLs locales (mismo nombre de archivo).</li>
 *   <li>Convierte en archivos las imágenes que se guardaron en base64 dentro de la tabla.</li>
 *   <li>Reescribe las URLs de S3 guardadas en el historial de solicitudes de aprobación.</li>
 * </ol>
 * Es idempotente: en los siguientes arranques no encuentra nada que migrar.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "storage.legacy-migration.enabled", havingValue = "true", matchIfMissing = true)
public class LegacyMediaMigration implements ApplicationRunner {

    private static final Pattern S3_URL =
            Pattern.compile("https?://[^/\"\\s]*amazonaws\\.com/([A-Za-z0-9][A-Za-z0-9._-]*)");

    private final JdbcTemplate jdbc;
    private final StoragePort storagePort;
    private final FileStorageService fileStorageService;
    private final Path stockDir;

    public LegacyMediaMigration(JdbcTemplate jdbc, StoragePort storagePort, FileStorageService fileStorageService,
                                @Value("${storage.stock-dir:./assets/stock}") String stockDir) {
        this.jdbc = jdbc;
        this.storagePort = storagePort;
        this.fileStorageService = fileStorageService;
        this.stockDir = Paths.get(stockDir).toAbsolutePath().normalize();
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            int copiadas = copiarImagenesDeStock();
            int s3 = migrarUrlsDeS3();
            int base64 = migrarImagenesBase64();
            int solicitudes = migrarUrlsEnSolicitudes();
            if (copiadas + s3 + base64 + solicitudes > 0) {
                log.info("Migración de multimedia: {} imágenes de stock copiadas, {} URLs de S3 reescritas, "
                        + "{} imágenes base64 convertidas, {} solicitudes actualizadas", copiadas, s3, base64, solicitudes);
            }
        } catch (RuntimeException e) {
            // La aplicación debe seguir arrancando aunque la migración falle
            log.error("La migración de multimedia heredada falló", e);
        }
    }

    int copiarImagenesDeStock() {
        if (!Files.isDirectory(stockDir)) {
            log.warn("No se encontró la carpeta de imágenes de stock {}", stockDir);
            return 0;
        }
        int copiadas = 0;
        try (Stream<Path> archivos = Files.list(stockDir)) {
            for (Path archivo : (Iterable<Path>) archivos.filter(Files::isRegularFile)::iterator) {
                String nombre = archivo.getFileName().toString();
                String contentType = MediaTypeFactory.getMediaType(nombre).map(Object::toString).orElse(null);
                if (contentType == null || !contentType.startsWith("image/") || storagePort.exists(nombre)) {
                    continue;
                }
                try (InputStream contenido = Files.newInputStream(archivo)) {
                    storagePort.store(nombre, contenido, Files.size(archivo), contentType);
                    copiadas++;
                }
            }
        } catch (IOException e) {
            log.error("No se pudieron copiar las imágenes de stock", e);
        }
        return copiadas;
    }

    int migrarUrlsDeS3() {
        List<Map<String, Object>> filas = jdbc.queryForList(
                "SELECT id, url_archivo FROM multimedia WHERE url_archivo LIKE '%amazonaws.com/%'");
        int migradas = 0;
        for (Map<String, Object> fila : filas) {
            Matcher matcher = S3_URL.matcher((String) fila.get("url_archivo"));
            if (!matcher.find()) {
                continue;
            }
            String clave = matcher.group(1);
            if (!storagePort.exists(clave)) {
                log.warn("Multimedia {}: no hay archivo local para {}, se conserva la URL de S3", fila.get("id"), clave);
                continue;
            }
            jdbc.update("UPDATE multimedia SET url_archivo = ? WHERE id = ?", storagePort.getPublicUrl(clave), fila.get("id"));
            migradas++;
        }
        return migradas;
    }

    int migrarImagenesBase64() {
        List<Object> ids = jdbc.queryForList("SELECT id FROM multimedia WHERE url_archivo LIKE 'data:%'", Object.class);
        int migradas = 0;
        for (Object id : ids) {
            // Se leen de a una porque cada fila puede pesar varios MB
            String dataUrl = jdbc.queryForObject("SELECT url_archivo FROM multimedia WHERE id = ?", String.class, id);
            try {
                String url = fileStorageService.storeDataUrl(dataUrl);
                jdbc.update("UPDATE multimedia SET url_archivo = ? WHERE id = ?", url, id);
                migradas++;
            } catch (IOException | IllegalArgumentException e) {
                log.warn("Multimedia {}: no se pudo convertir la imagen base64 ({})", id, e.getMessage());
            }
        }
        return migradas;
    }

    int migrarUrlsEnSolicitudes() {
        List<Map<String, Object>> filas = jdbc.queryForList(
                "SELECT id_solicitud, datos_propuestos::text AS propuestos, datos_originales::text AS originales "
                        + "FROM solicitudes_aprobacion "
                        + "WHERE datos_propuestos::text LIKE '%amazonaws.com/%' OR datos_originales::text LIKE '%amazonaws.com/%'");
        for (Map<String, Object> fila : filas) {
            jdbc.update("UPDATE solicitudes_aprobacion SET datos_propuestos = ?::jsonb, datos_originales = ?::jsonb "
                            + "WHERE id_solicitud = ?",
                    reescribirUrls((String) fila.get("propuestos")),
                    reescribirUrls((String) fila.get("originales")),
                    fila.get("id_solicitud"));
        }
        return filas.size();
    }

    private String reescribirUrls(String json) {
        if (json == null) {
            return null;
        }
        Matcher matcher = S3_URL.matcher(json);
        StringBuilder resultado = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(resultado, Matcher.quoteReplacement(storagePort.getPublicUrl(matcher.group(1))));
        }
        matcher.appendTail(resultado);
        return resultado.toString();
    }
}
