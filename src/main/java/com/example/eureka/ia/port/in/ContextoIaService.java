package com.example.eureka.ia.port.in;

import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.ia.domain.model.ContextoEmprendimientoIa;
import com.example.eureka.ia.domain.model.ContextoUsuarioIa;

/**
 * Arma el contexto que se envía a la IA a partir de datos persistidos (T5.3, T5.8, RNF-05) y solo con
 * campos consentidos (RNF-17). No controla permisos: quien lo llama ya verificó que el emprendimiento o
 * el usuario son los del usuario autenticado.
 */
public interface ContextoIaService {

    /** Perfil del dueño, descripción e indicadores de un emprendimiento (sin avance de roadmap) */
    ContextoEmprendimientoIa contextoDeEmprendimiento(Emprendimientos emprendimiento);

    /**
     * Perfil y emprendimientos del usuario, con el avance de cada roadmap vigente (RF-19)
     *
     * @param idEmprendimientoFoco emprendimiento propio en foco, o null
     */
    ContextoUsuarioIa contextoDeUsuario(Integer idUsuario, Integer idEmprendimientoFoco);
}
