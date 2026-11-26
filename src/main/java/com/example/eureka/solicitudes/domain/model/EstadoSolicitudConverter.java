package com.example.eureka.solicitudes.domain.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.List;
import java.util.Locale;

/**
 * Lectura tolerante de {@code solicitudes_aprobacion.estado_solicitud}. La base heredada tiene filas con
 * {@code 'REVISION'}, que no es un valor del enum (con {@code @Enumerated} cargar esa solicitud daba 500):
 * se lee como {@link SolicitudAprobacion.EstadoSolicitud#EN_REVISION}. Al escribir se guarda siempre el
 * nombre canónico del enum. No modifica datos por sí solo: una fila heredada solo cambia si la aplicación
 * cambia su estado (por ejemplo, al aprobarla).
 */
@Converter
public class EstadoSolicitudConverter implements AttributeConverter<SolicitudAprobacion.EstadoSolicitud, String> {

    /** Valor heredado de la versión 1 equivalente a EN_REVISION */
    static final String REVISION_HEREDADO = "REVISION";

    /**
     * Valores de la columna que se leen como {@code estado}: su nombre canónico y, para EN_REVISION,
     * también el heredado 'REVISION'. Para las consultas nativas por estado.
     */
    public static List<String> valoresEnBase(SolicitudAprobacion.EstadoSolicitud estado) {
        return estado == SolicitudAprobacion.EstadoSolicitud.EN_REVISION
                ? List.of(estado.name(), REVISION_HEREDADO)
                : List.of(estado.name());
    }

    @Override
    public String convertToDatabaseColumn(SolicitudAprobacion.EstadoSolicitud estado) {
        return estado == null ? null : estado.name();
    }

    @Override
    public SolicitudAprobacion.EstadoSolicitud convertToEntityAttribute(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String normalizado = valor.trim().toUpperCase(Locale.ROOT);
        if (REVISION_HEREDADO.equals(normalizado)) {
            return SolicitudAprobacion.EstadoSolicitud.EN_REVISION;
        }
        // Cualquier otro valor desconocido sigue siendo un error de datos (no se inventa un estado)
        return SolicitudAprobacion.EstadoSolicitud.valueOf(normalizado);
    }
}
