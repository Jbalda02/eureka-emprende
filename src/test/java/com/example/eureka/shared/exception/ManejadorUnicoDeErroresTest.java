package com.example.eureka.shared.exception;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.ControllerAdvice;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regresión del bug de las BusinessException respondidas con 500: con dos {@code @ControllerAdvice}
 * que manejan {@code Exception}, el que gana depende del orden de escaneo de clases.
 */
class ManejadorUnicoDeErroresTest {

    @Test
    void existeUnSoloControllerAdviceEnLaAplicacion() {
        ClassPathScanningCandidateComponentProvider escaner = new ClassPathScanningCandidateComponentProvider(false);
        escaner.addIncludeFilter(new AnnotationTypeFilter(ControllerAdvice.class));

        assertThat(escaner.findCandidateComponents("com.example.eureka"))
                .extracting(BeanDefinition::getBeanClassName)
                .containsExactly(GlobalExceptionHandler.class.getName());
    }
}
