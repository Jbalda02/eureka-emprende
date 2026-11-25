package com.example.eureka.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Reloj único de la aplicación. Los servicios con reglas de vigencia lo reciben inyectado para que
 * las pruebas puedan fijar el tiempo (por ejemplo, el vencimiento de los enlaces de RNF-08).
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
