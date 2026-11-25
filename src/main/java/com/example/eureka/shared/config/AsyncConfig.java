package com.example.eureka.shared.config;

import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;

import java.util.Map;

/**
 * Habilita {@code @Async} sobre el ejecutor que configura Spring Boot ({@code applicationTaskExecutor}).
 * El decorador copia el MDC (correlationId, RNF-15) del hilo de la petición al hilo de la tarea.
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean
    public TaskDecorator mdcTaskDecorator() {
        return tarea -> {
            Map<String, String> contextoPeticion = MDC.getCopyOfContextMap();
            return () -> {
                Map<String, String> contextoPrevio = MDC.getCopyOfContextMap();
                establecer(contextoPeticion);
                try {
                    tarea.run();
                } finally {
                    establecer(contextoPrevio);
                }
            };
        };
    }

    private static void establecer(Map<String, String> contexto) {
        if (contexto == null) {
            MDC.clear();
        } else {
            MDC.setContextMap(contexto);
        }
    }
}
