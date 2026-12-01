package com.example.eureka.roadmap.domain.model;

import com.example.eureka.ia.domain.model.ContextoEmprendimientoIa;
import com.example.eureka.ia.domain.model.HitoIa;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Hitos verificables con datos del sistema (RF-13): una tarea con hito se cierra sola cuando se cumple.
 * Los umbrales son valores límite (Entregable 04): se cumplen al llegar exactamente al valor.
 */
public enum HitoRoadmap {

    PERFIL_COMPLETO("Los seis atributos del perfil de emprendedor están registrados") {
        @Override
        public boolean alcanzado(ContextoEmprendimientoIa c) {
            return c.perfil().completo();
        }
    },
    FOTO_PERFIL("El emprendedor cargó su foto de perfil") {
        @Override
        public boolean alcanzado(ContextoEmprendimientoIa c) {
            return c.indicadores().fotoPerfil();
        }
    },
    DESCRIPCION_COMPLETA("El emprendimiento tiene registradas su historia y su objetivo") {
        @Override
        public boolean alcanzado(ContextoEmprendimientoIa c) {
            return c.descripcionCompleta();
        }
    },
    EMPRENDIMIENTO_PUBLICADO("El emprendimiento está publicado") {
        @Override
        public boolean alcanzado(ContextoEmprendimientoIa c) {
            return c.publicado();
        }
    },
    MULTIMEDIA_CARGADA("El emprendimiento tiene al menos una imagen cargada") {
        @Override
        public boolean alcanzado(ContextoEmprendimientoIa c) {
            return c.indicadores().imagenes() >= 1;
        }
    },
    QR_ACTIVO("El código QR de valoración está activo") {
        @Override
        public boolean alcanzado(ContextoEmprendimientoIa c) {
            return c.indicadores().qrActivo();
        }
    },
    PRIMERA_VALORACION("El emprendimiento recibió su primera valoración") {
        @Override
        public boolean alcanzado(ContextoEmprendimientoIa c) {
            return c.indicadores().valoraciones() >= 1;
        }
    },
    VALORACIONES_5("El emprendimiento recibió al menos " + HitoRoadmap.VALORACIONES_OBJETIVO + " valoraciones") {
        @Override
        public boolean alcanzado(ContextoEmprendimientoIa c) {
            return c.indicadores().valoraciones() >= VALORACIONES_OBJETIVO;
        }
    },
    PROMEDIO_4("El promedio de las valoraciones es de 4,0 estrellas o más") {
        @Override
        public boolean alcanzado(ContextoEmprendimientoIa c) {
            BigDecimal promedio = c.indicadores().promedioEstrellas();
            return c.indicadores().valoraciones() >= 1 && promedio != null
                    && promedio.compareTo(PROMEDIO_OBJETIVO) >= 0;
        }
    },
    AUTOEVALUACION_REALIZADA("Se completó al menos una autoevaluación") {
        @Override
        public boolean alcanzado(ContextoEmprendimientoIa c) {
            return c.indicadores().autoevaluaciones() >= 1;
        }
    },
    VISUALIZACIONES_50("El emprendimiento alcanzó " + HitoRoadmap.VISUALIZACIONES_OBJETIVO + " visualizaciones") {
        @Override
        public boolean alcanzado(ContextoEmprendimientoIa c) {
            return c.indicadores().visualizaciones() >= VISUALIZACIONES_OBJETIVO;
        }
    };

    public static final int VALORACIONES_OBJETIVO = 5;
    public static final BigDecimal PROMEDIO_OBJETIVO = new BigDecimal("4.0");
    public static final int VISUALIZACIONES_OBJETIVO = 50;

    private final String descripcion;

    HitoRoadmap(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getDescripcion() {
        return descripcion;
    }

    /** true si los datos del emprendimiento cumplen el hito */
    public abstract boolean alcanzado(ContextoEmprendimientoIa contexto);

    /** Vacío si el código no es un hito conocido (o es "NINGUNO"): la tarea queda MANUAL */
    public static Optional<HitoRoadmap> desde(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return Optional.empty();
        }
        String limpio = codigo.trim().toUpperCase();
        return Arrays.stream(values()).filter(h -> h.name().equals(limpio)).findFirst();
    }

    /** Catálogo que se ofrece a la IA para clasificar las tareas */
    public static List<HitoIa> paraIa() {
        return Arrays.stream(values()).map(h -> new HitoIa(h.name(), h.descripcion)).toList();
    }
}
