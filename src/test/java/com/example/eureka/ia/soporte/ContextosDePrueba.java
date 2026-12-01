package com.example.eureka.ia.soporte;

import com.example.eureka.ia.domain.model.ContextoEmprendimientoIa;
import com.example.eureka.ia.domain.model.ContextoUsuarioIa;
import com.example.eureka.ia.domain.model.IndicadoresIa;
import com.example.eureka.ia.domain.model.PerfilIa;

import java.math.BigDecimal;
import java.util.List;

/** Contextos de IA de ejemplo para las pruebas */
public final class ContextosDePrueba {

    public static final PerfilIa PERFIL_COMPLETO = new PerfilIa("Alimentos", "Crecimiento", "Abrir un local", 18L, 3, "Guayaquil");

    private ContextosDePrueba() {
    }

    public static IndicadoresIa indicadores(long vistas, long valoraciones, String promedio, long autoevaluaciones) {
        return new IndicadoresIa(vistas, valoraciones, promedio == null ? null : new BigDecimal(promedio),
                autoevaluaciones, null, false, 0, false);
    }

    public static ContextoEmprendimientoIa emprendimiento(Integer id, String nombre, IndicadoresIa indicadores) {
        return new ContextoEmprendimientoIa(id, nombre, "PUBLICADO", "Nació en la universidad", "Crecer",
                PERFIL_COMPLETO, indicadores, "Validación", List.of("Atención al cliente"), null);
    }

    public static ContextoEmprendimientoIa basico() {
        return emprendimiento(3, "Café del Campus", indicadores(161, 9, "4.30", 1));
    }

    public static ContextoUsuarioIa usuario(ContextoEmprendimientoIa... emprendimientos) {
        return new ContextoUsuarioIa(PERFIL_COMPLETO, List.of(emprendimientos), null);
    }
}
