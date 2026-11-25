package com.example.eureka.shared.config;

import com.example.eureka.shared.storage.FileStorageService;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RNF-17: por defecto el SQL y sus parámetros (correos, nombres, hashes) no van al log; solo el perfil
 * opcional "sql" los vuelca. Y el prefijo de archivos privados no distingue mayúsculas.
 */
class ConfiguracionLogsSqlTest {

    @Test
    void porDefectoNoSeRegistraElSqlNiSusParametros() throws Exception {
        Properties propiedades = PropertiesLoaderUtils.loadProperties(new ClassPathResource("application.properties"));

        assertThat(propiedades.getProperty("spring.jpa.show-sql")).isEqualTo("false");
        assertThat(propiedades.getProperty("logging.level.org.hibernate.SQL")).isEqualTo("WARN");
        assertThat(propiedades.getProperty("logging.level.org.hibernate.type.descriptor.sql.BasicBinder")).isEqualTo("WARN");
        assertThat(propiedades.getProperty("logging.level.org.hibernate.orm.jdbc.bind")).isEqualTo("WARN");
    }

    @Test
    void elPerfilSqlLoActivaSoloAPedido() throws Exception {
        Properties sql = PropertiesLoaderUtils.loadProperties(new ClassPathResource("application-sql.properties"));

        assertThat(sql.getProperty("spring.jpa.show-sql")).isEqualTo("true");
        assertThat(sql.getProperty("logging.level.org.hibernate.orm.jdbc.bind")).isEqualTo("TRACE");
    }

    @Test
    void elPrefijoPrivadoNoDistingueMayusculas() {
        assertThat(FileStorageService.esClavePrivada("privado-a.jpg")).isTrue();
        assertThat(FileStorageService.esClavePrivada("PRIVADO-a.jpg")).isTrue();
        assertThat(FileStorageService.esClavePrivada("Privado-a.jpg")).isTrue();
        assertThat(FileStorageService.esClavePrivada("logo-privado-a.jpg")).isFalse();
        assertThat(FileStorageService.esClavePrivada("priv.jpg")).isFalse();
        assertThat(FileStorageService.esClavePrivada(null)).isFalse();
    }
}
