package com.example.eureka.ia.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Tabla de precios configurable para el costo estimado (RF-33) */
class PreciosIaTest {

    @Test
    void vaciaUsaLosPreciosPorDefecto() {
        PreciosIa precios = PreciosIa.desde("");

        assertThat(precios.de("claude-haiku-5-5")).hasValueSatisfying(p -> {
            assertThat(p.entradaPorMillon()).isEqualByComparingTo("0.10");
            assertThat(p.salidaPorMillon()).isEqualByComparingTo("0.50");
        });
        assertThat(precios.de("claude-opus-5-5")).isPresent();
    }

    @Test
    void unModeloConSufijoDeFechaUsaElPrecioDeSuPrefijo() {
        PreciosIa precios = PreciosIa.desde("claude-haiku-5-5:0.10:0.50");

        assertThat(precios.de("claude-haiku-5-5-20261001")).isPresent();
        assertThat(precios.de("CLAUDE-HAIKU-5-5")).isPresent();
        // Un nombre que solo empieza igual no es el mismo modelo
        assertThat(precios.de("claude-haiku-5-50")).isEmpty();
        assertThat(precios.de("gpt-5")).isEmpty();
        assertThat(precios.de(null)).isEmpty();
    }

    @Test
    void ignoraLasEntradasMalFormadas() {
        PreciosIa precios = PreciosIa.desde("a:1:2, roto, b:x:1, c:-1:2, d:3:4");

        assertThat(precios.todos()).extracting(PreciosIa.PrecioModeloIa::modelo).containsExactlyInAnyOrder("a", "d");
    }

    @Test
    void elCostoEsTokensPorPrecioEntreUnMillon() {
        PreciosIa.PrecioModeloIa haiku = PreciosIa.desde("").de("claude-haiku-5-5").orElseThrow();

        // Medido: un roadmap con Haiku usó 2 645 tokens de entrada y 2 897 de salida
        BigDecimal costo = PreciosIa.costo(haiku, 2645, 2897);

        assertThat(costo).isEqualByComparingTo("0.0017130"); // 0.0002645 + 0.0014485
    }
}
