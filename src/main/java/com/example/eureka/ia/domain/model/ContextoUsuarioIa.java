package com.example.eureka.ia.domain.model;

import java.util.List;

/**
 * Contexto del asistente (T5.8, RF-19): el perfil y los emprendimientos del usuario autenticado, nunca
 * los de otro usuario.
 *
 * @param idEmprendimientoFoco emprendimiento en el que se centra la conversación, o null para todos
 */
public record ContextoUsuarioIa(PerfilIa perfil, List<ContextoEmprendimientoIa> emprendimientos,
                                Integer idEmprendimientoFoco) {

    /** Fuentes de datos que alimentan el contexto (RNF-05) */
    public static final String FUENTES = "perfil_emprendedor,emprendimientos,descripcion_emprendimiento,"
            + "metricas_generales,valoraciones,autoevaluaciones,emprendimiento_qr,multimedia,roadmap,conversacion";

    public ContextoUsuarioIa {
        perfil = perfil == null ? PerfilIa.VACIO : perfil;
        emprendimientos = emprendimientos == null ? List.of() : List.copyOf(emprendimientos);
    }

    /** Los emprendimientos a considerar: solo el foco si se indicó */
    public List<ContextoEmprendimientoIa> considerados() {
        if (idEmprendimientoFoco == null) {
            return emprendimientos;
        }
        return emprendimientos.stream().filter(e -> idEmprendimientoFoco.equals(e.idEmprendimiento())).toList();
    }
}
