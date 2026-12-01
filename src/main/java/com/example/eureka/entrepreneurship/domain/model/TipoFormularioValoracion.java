package com.example.eureka.entrepreneurship.domain.model;

import java.util.Locale;

/**
 * Formulario de valoración que corresponde a un emprendimiento según su tipo (RF-07, T4.3): de producto,
 * {@code EVALUACION_PRODUCTO}; de servicio o de cualquier otro tipo (Startup, sin tipo),
 * {@code EVALUACION_SERVICIO}. Es la misma regla que aplica el frontend con {@code nombreTipoEmprendimiento}
 * (el {@code sub_tipo} de {@code tipos_emprendimiento}).
 */
public final class TipoFormularioValoracion {

    public static final String EVALUACION_SERVICIO = "EVALUACION_SERVICIO";
    public static final String EVALUACION_PRODUCTO = "EVALUACION_PRODUCTO";

    private TipoFormularioValoracion() {
    }

    public static String para(Emprendimientos emprendimiento) {
        String subTipo = emprendimiento == null || emprendimiento.getTiposEmprendimientos() == null
                ? null : emprendimiento.getTiposEmprendimientos().getSubTipo();
        return subTipo != null && subTipo.toLowerCase(Locale.ROOT).contains("producto")
                ? EVALUACION_PRODUCTO : EVALUACION_SERVICIO;
    }
}
