package com.example.eureka.ia.domain.model;

/**
 * Atributos del perfil de emprendedor que se pueden enviar al proveedor (RF-02, consentimiento 1.1).
 * Por diseño no tiene nombre, correo, identificación, fecha de nacimiento ni foto (RNF-17). Cualquier
 * campo puede ser null si el emprendedor no lo registró.
 */
public record PerfilIa(String sector, String etapa, String objetivo, Long antiguedadMeses,
                       Integer tamanoEquipo, String ciudad) {

    public static final PerfilIa VACIO = new PerfilIa(null, null, null, null, null, null);

    /** Los seis atributos registrados (hito PERFIL_COMPLETO) */
    public boolean completo() {
        return sector != null && etapa != null && objetivo != null && antiguedadMeses != null
                && tamanoEquipo != null && ciudad != null;
    }
}
