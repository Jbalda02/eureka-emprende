package com.example.eureka.perfil.domain.model;

import com.example.eureka.shared.exception.RecursoNoEncontradoException;

import java.util.Arrays;

/**
 * Catálogos del perfil de emprendedor y los textos que los nombran en los mensajes. El segmento de
 * ruta es el {@code {tipo}} de /v1/catalogos/{tipo}.
 */
public enum TipoCatalogo {

    SECTORES("sectores", "sector", true),
    ETAPAS("etapas", "etapa", false),
    OBJETIVOS("objetivos", "objetivo", true);

    private final String ruta;
    private final String nombre;
    private final boolean masculino;

    TipoCatalogo(String ruta, String nombre, boolean masculino) {
        this.ruta = ruta;
        this.nombre = nombre;
        this.masculino = masculino;
    }

    public String getRuta() {
        return ruta;
    }

    public static TipoCatalogo desdeRuta(String ruta) {
        return Arrays.stream(values())
                .filter(t -> t.ruta.equalsIgnoreCase(ruta == null ? "" : ruta.trim()))
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("El catálogo '" + ruta + "' no existe"));
    }

    /** "el sector", "la etapa" */
    public String conArticulo() {
        return (masculino ? "el " : "la ") + nombre;
    }

    /** "un sector", "una etapa" */
    public String conIndefinido() {
        return (masculino ? "un " : "una ") + nombre;
    }

    public String noExiste(Integer id) {
        return "No existe " + conArticulo() + " con id " + id;
    }

    public String inactivo() {
        return (masculino ? "El " : "La ") + nombre + (masculino ? " seleccionado" : " seleccionada")
                + " ya no está disponible";
    }

    public String nombreRepetido(String valor) {
        return "Ya existe " + conIndefinido() + " con el nombre \"" + valor + "\"";
    }

    public String enUso(String valor, long usos) {
        String pronombre = masculino ? "lo" : "la";
        return "No se puede eliminar " + conArticulo() + " \"" + valor + "\" porque " + pronombre + " usa"
                + (usos == 1 ? " 1 perfil" : "n " + usos + " perfiles")
                + ". Desactíva" + pronombre + " en su lugar";
    }
}
