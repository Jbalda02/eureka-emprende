package com.example.eureka.ia.infrastructure.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Selección del proveedor de IA por variables de entorno (T5.1, RF-32) */
class SeleccionProveedorIaTest {

    @Test
    void sinProveedorNiClaveSeUsaLaPlantilla() {
        SeleccionProveedorIa s = SeleccionProveedorIa.resolver("", "", "", "");

        assertThat(s.proveedor()).isEqualTo("plantilla");
        assertThat(s.apiKey()).isNull();
        assertThat(s.esPlantilla()).isTrue();
    }

    @Test
    void sinProveedorPeroConClaveSeUsaAnthropicConClaudeOpus55() {
        SeleccionProveedorIa s = SeleccionProveedorIa.resolver(null, "clave-a", null, null);

        assertThat(s.proveedor()).isEqualTo("anthropic");
        assertThat(s.modelo()).isEqualTo("claude-opus-5-5");
        assertThat(s.apiKey()).isEqualTo("clave-a");
    }

    @Test
    void anthropicSinClaveCaeALaPlantilla() {
        assertThat(SeleccionProveedorIa.resolver("anthropic", " ", "clave-gpt", null).proveedor()).isEqualTo("plantilla");
    }

    @Test
    void openaiSinAiApiKeyUsaGptKeyPorCompatibilidadConElModeloDeGptRoadmap() {
        SeleccionProveedorIa s = SeleccionProveedorIa.resolver("OpenAI", "", "clave-gpt", "");

        assertThat(s.proveedor()).isEqualTo("openai");
        assertThat(s.apiKey()).isEqualTo("clave-gpt");
        assertThat(s.modelo()).isEqualTo("gpt-4o-mini");
    }

    @Test
    void openaiPrefiereAiApiKeySobreGptKey() {
        assertThat(SeleccionProveedorIa.resolver("openai", "clave-nueva", "clave-gpt", null).apiKey()).isEqualTo("clave-nueva");
    }

    @Test
    void openaiSinNingunaClaveCaeALaPlantilla() {
        assertThat(SeleccionProveedorIa.resolver("openai", "", "", null).proveedor()).isEqualTo("plantilla");
    }

    @Test
    void gptKeySolaNoActivaOpenAiSiNoSeEligeExplicitamente() {
        assertThat(SeleccionProveedorIa.resolver("", "", "clave-gpt", null).proveedor()).isEqualTo("plantilla");
    }

    @ParameterizedTest
    @CsvSource({"plantilla,clave", "PLANTILLA,clave", "desconocido,clave"})
    void plantillaExplicitaODesconocidoUsanLaPlantillaAunqueHayaClave(String proveedor, String clave) {
        assertThat(SeleccionProveedorIa.resolver(proveedor, clave, clave, null).proveedor()).isEqualTo("plantilla");
    }

    @Test
    void aiModelReemplazaAlModeloPorDefecto() {
        assertThat(SeleccionProveedorIa.resolver("anthropic", "k", null, " claude-sonnet-5-5 ").modelo())
                .isEqualTo("claude-sonnet-5-5");
    }

    @ParameterizedTest
    @CsvSource(value = {"high,max,medium,high", "'',max,medium,max", "' ','',medium,medium", "NULL,NULL,low,low"},
            nullValues = "NULL")
    void elEffortEspecificoGanaLuegoElGeneralLuegoElPorDefecto(String especifico, String general, String porDefecto,
                                                               String esperado) {
        assertThat(ConfiguracionIa.effort(especifico, general, porDefecto)).isEqualTo(esperado);
    }

    @Test
    void elToStringNuncaMuestraLaClave() {
        assertThat(SeleccionProveedorIa.resolver("anthropic", "sk-secreta", null, null).toString())
                .doesNotContain("sk-secreta").contains("****");
    }
}
