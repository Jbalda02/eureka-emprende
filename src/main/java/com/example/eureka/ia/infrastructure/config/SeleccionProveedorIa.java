package com.example.eureka.ia.infrastructure.config;

import com.example.eureka.ia.infrastructure.adapter.AnthropicProveedorIa;
import com.example.eureka.ia.infrastructure.adapter.OpenAiProveedorIa;
import com.example.eureka.ia.infrastructure.adapter.PlantillaProveedorIa;

import java.util.Locale;

/**
 * Regla de selección del proveedor de IA por variables de entorno (T5.1, RF-32):
 * <ul>
 *   <li>{@code AI_PROVIDER} vacío: anthropic si hay {@code AI_API_KEY}; si no, plantilla.</li>
 *   <li>{@code AI_PROVIDER=anthropic}: usa {@code AI_API_KEY}; sin ella, plantilla.</li>
 *   <li>{@code AI_PROVIDER=openai}: usa {@code AI_API_KEY} o, si está vacía, {@code GPT_KEY}
 *       (compatibilidad con la v1); sin ninguna, plantilla.</li>
 *   <li>{@code AI_PROVIDER=plantilla}: plantilla, aunque haya claves.</li>
 *   <li>Un valor desconocido: plantilla (la aplicación arranca igual; queda un WARN en el log).</li>
 * </ul>
 * {@code AI_MODEL} vacío toma el modelo por defecto del proveedor. Cambiar de proveedor es cambiar estas
 * variables y reiniciar: el roadmap y el asistente no cambian.
 *
 * @param motivo explicación para el log de arranque
 */
public record SeleccionProveedorIa(String proveedor, String apiKey, String modelo, String motivo) {

    public static SeleccionProveedorIa resolver(String aiProvider, String aiApiKey, String gptKey, String aiModel) {
        String pedido = aiProvider == null ? "" : aiProvider.trim().toLowerCase(Locale.ROOT);
        String clave = vacio(aiApiKey) ? null : aiApiKey.trim();
        switch (pedido) {
            case "" -> {
                return clave != null
                        ? anthropic(clave, aiModel, "AI_PROVIDER vacío y AI_API_KEY definida")
                        : plantilla("AI_PROVIDER vacío y sin AI_API_KEY");
            }
            case AnthropicProveedorIa.NOMBRE -> {
                return clave != null
                        ? anthropic(clave, aiModel, "AI_PROVIDER=anthropic")
                        : plantilla("AI_PROVIDER=anthropic sin AI_API_KEY");
            }
            case OpenAiProveedorIa.NOMBRE -> {
                String claveOpenAi = clave != null ? clave : vacio(gptKey) ? null : gptKey.trim();
                if (claveOpenAi == null) {
                    return plantilla("AI_PROVIDER=openai sin AI_API_KEY ni GPT_KEY");
                }
                return new SeleccionProveedorIa(OpenAiProveedorIa.NOMBRE, claveOpenAi,
                        vacio(aiModel) ? OpenAiProveedorIa.MODELO_POR_DEFECTO : aiModel.trim(),
                        clave != null ? "AI_PROVIDER=openai" : "AI_PROVIDER=openai con GPT_KEY");
            }
            case PlantillaProveedorIa.NOMBRE -> {
                return plantilla("AI_PROVIDER=plantilla");
            }
            default -> {
                return plantilla("AI_PROVIDER desconocido: " + pedido);
            }
        }
    }

    public boolean esPlantilla() {
        return PlantillaProveedorIa.NOMBRE.equals(proveedor);
    }

    /** Nunca muestra la clave */
    @Override
    public String toString() {
        return "SeleccionProveedorIa[proveedor=" + proveedor + ", modelo=" + modelo + ", apiKey="
                + (apiKey == null ? "-" : "****") + ", motivo=" + motivo + "]";
    }

    private static SeleccionProveedorIa anthropic(String clave, String modelo, String motivo) {
        return new SeleccionProveedorIa(AnthropicProveedorIa.NOMBRE, clave,
                vacio(modelo) ? AnthropicProveedorIa.MODELO_POR_DEFECTO : modelo.trim(), motivo);
    }

    private static SeleccionProveedorIa plantilla(String motivo) {
        return new SeleccionProveedorIa(PlantillaProveedorIa.NOMBRE, null, PlantillaProveedorIa.MODELO, motivo);
    }

    private static boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }
}
