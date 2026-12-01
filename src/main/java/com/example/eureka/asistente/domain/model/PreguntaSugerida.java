package com.example.eureka.asistente.domain.model;

/** Preguntas frecuentes predefinidas del chat (RF-22). El código es estable; el texto se envía como mensaje */
public enum PreguntaSugerida {

    VISUALIZACIONES("¿Cómo van mis visualizaciones?"),
    SIGUIENTE_PASO("¿Cuál es mi siguiente paso?"),
    VALORACIONES("¿Qué dicen las valoraciones de mi emprendimiento?"),
    AUTOEVALUACION("¿Qué debería mejorar según mi última autoevaluación?"),
    AVANCE_ROADMAP("¿Cómo va el avance de mi roadmap?"),
    ESTADO_EMPRENDIMIENTOS("¿En qué estado están mis emprendimientos?");

    private final String texto;

    PreguntaSugerida(String texto) {
        this.texto = texto;
    }

    public String getTexto() {
        return texto;
    }
}
