package com.example.eureka.solicitudes.domain.model;

import com.example.eureka.solicitudes.domain.model.SolicitudAprobacion.EstadoSolicitud;
import jakarta.persistence.Convert;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Lectura tolerante del estado heredado 'REVISION' (la solicitud 5 de la base daba 500 al aprobarse) */
class EstadoSolicitudConverterTest {

    private final EstadoSolicitudConverter converter = new EstadoSolicitudConverter();

    @Test
    void elValorHeredadoRevisionSeLeeComoEnRevision() {
        assertThat(converter.convertToEntityAttribute("REVISION")).isEqualTo(EstadoSolicitud.EN_REVISION);
        assertThat(converter.convertToEntityAttribute(" revision ")).isEqualTo(EstadoSolicitud.EN_REVISION);
    }

    @ParameterizedTest
    @EnumSource(EstadoSolicitud.class)
    void cadaEstadoSeEscribeConSuNombreCanonicoYSeLeeIgual(EstadoSolicitud estado) {
        String enBase = converter.convertToDatabaseColumn(estado);

        assertThat(enBase).isEqualTo(estado.name());
        assertThat(converter.convertToEntityAttribute(enBase)).isEqualTo(estado);
    }

    @Test
    void alEscribirNuncaSeGuardaElValorHeredado() {
        assertThat(converter.convertToDatabaseColumn(converter.convertToEntityAttribute("REVISION")))
                .isEqualTo("EN_REVISION");
    }

    @Test
    void nuloYVacioSeLeenComoNulo() {
        assertThat(converter.convertToEntityAttribute(null)).isNull();
        assertThat(converter.convertToEntityAttribute("  ")).isNull();
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
    }

    @Test
    void unValorDesconocidoSigueSiendoUnError() {
        assertThatThrownBy(() -> converter.convertToEntityAttribute("ARCHIVADO"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void laEntidadUsaElConverter() throws NoSuchFieldException {
        Convert convert = SolicitudAprobacion.class.getDeclaredField("estadoSolicitud").getAnnotation(Convert.class);

        assertThat(convert).isNotNull();
        assertThat(convert.converter()).isEqualTo(EstadoSolicitudConverter.class);
    }
}
