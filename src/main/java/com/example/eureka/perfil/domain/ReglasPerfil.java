package com.example.eureka.perfil.domain;

import com.example.eureka.shared.exception.DatosInvalidosException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Reglas del perfil que no expresa Bean Validation (límites inferiores de fechas) y el cálculo de la
 * antigüedad. Los límites de tamaño de equipo y antigüedad son PROVISIONALES: el Entregable 04 los deja
 * pendientes de acordar con el Product Owner.
 */
public final class ReglasPerfil {

    /** Fecha mínima admitida para el nacimiento y el inicio de actividades */
    public static final LocalDate FECHA_MINIMA = LocalDate.of(1900, 1, 1);
    public static final int TAMANO_EQUIPO_MINIMO = 1;
    public static final int TAMANO_EQUIPO_MAXIMO = 1000;
    public static final int LARGO_MAXIMO_NOMBRE = 100;
    public static final int LARGO_MAXIMO_CORREO = 254;
    public static final String ROL_EMPRENDEDOR = "EMPRENDEDOR";

    private ReglasPerfil() {
    }

    public static void validarFechaNacimiento(LocalDateTime fechaNacimiento) {
        if (fechaNacimiento != null && fechaNacimiento.toLocalDate().isBefore(FECHA_MINIMA)) {
            throw new DatosInvalidosException("fechaNacimiento", "La fecha de nacimiento no puede ser anterior a 1900-01-01");
        }
    }

    public static void validarFechaInicioActividades(LocalDate fechaInicio) {
        if (fechaInicio != null && fechaInicio.isBefore(FECHA_MINIMA)) {
            throw new DatosInvalidosException("fechaInicioActividades",
                    "La fecha de inicio de actividades no puede ser anterior a 1900-01-01");
        }
    }

    /**
     * La base guarda solo la fecha de nacimiento: se descarta la hora (el frontend envía toISOString(),
     * p. ej. 05:00 UTC) para que el PUT responda lo mismo que el GET: "2001-05-10T00:00:00"
     */
    public static LocalDateTime soloFecha(LocalDateTime fecha) {
        return fecha == null ? null : fecha.toLocalDate().atStartOfDay();
    }

    /** Meses completos desde el inicio de actividades; null si no se registró */
    public static Long antiguedadMeses(LocalDate fechaInicio, LocalDate hoy) {
        if (fechaInicio == null) {
            return null;
        }
        return Math.max(0, ChronoUnit.MONTHS.between(fechaInicio, hoy));
    }
}
