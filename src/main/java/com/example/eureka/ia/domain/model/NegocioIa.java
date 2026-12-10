package com.example.eureka.ia.domain.model;

import java.util.List;

/**
 * Lo que el emprendedor registró sobre su NEGOCIO (no sobre su perfil personal): qué ofrece, a quién, qué
 * lo diferencia, tipo, categorías, ciudad y año de creación. Es la base del roadmap (RF-12). Solo campos
 * declarados en el consentimiento vigente (RNF-17).
 *
 * @param tipo            tipo y subtipo, p. ej. "Emprendimiento - Servicio"
 * @param anioCreacion    año en que empezó el negocio, o null
 * @param oferta          respuesta a "¿Qué ofrece?"
 * @param diferenciador   respuesta a "¿Qué lo hace diferente o innovador?"
 * @param publicoObjetivo respuesta a "¿A qué público objetivo te diriges?"
 */
public record NegocioIa(String tipo, List<String> categorias, String ciudad, Integer anioCreacion,
                        String oferta, String diferenciador, String publicoObjetivo) {

    public static final NegocioIa VACIO = new NegocioIa(null, List.of(), null, null, null, null, null);

    public NegocioIa {
        categorias = categorias == null ? List.of() : List.copyOf(categorias);
    }
}
