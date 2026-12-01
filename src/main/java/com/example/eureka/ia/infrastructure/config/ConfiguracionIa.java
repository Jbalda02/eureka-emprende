package com.example.eureka.ia.infrastructure.config;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.example.eureka.ia.infrastructure.adapter.AnthropicProveedorIa;
import com.example.eureka.ia.infrastructure.adapter.OpenAiProveedorIa;
import com.example.eureka.ia.infrastructure.adapter.PlantillaProveedorIa;
import com.example.eureka.ia.port.out.ProveedorIa;
import com.example.eureka.shared.logging.RegistroOperacion;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Elige el adaptador del proveedor de IA al arrancar según {@link SeleccionProveedorIa} (T5.1, RF-32).
 * Variables: AI_PROVIDER, AI_API_KEY, AI_MODEL, AI_TIMEOUT_SEGUNDOS, AI_MAX_REINTENTOS, AI_EFFORT,
 * AI_EFFORT_ROADMAP, AI_EFFORT_ASISTENTE, AI_ANTHROPIC_FALLBACKS y GPT_KEY (ver .env.example). Ninguna
 * llamada a la red ocurre al arrancar.
 */
@Slf4j
@Configuration
public class ConfiguracionIa {

    @Bean
    public PlantillaProveedorIa plantillaProveedorIa() {
        return new PlantillaProveedorIa();
    }

    /** El proveedor que usan el roadmap y el asistente; la plantilla también es un bean, para el respaldo */
    @Bean
    @Primary
    public ProveedorIa proveedorIa(@Value("${app.ia.proveedor:}") String proveedor,
                                   @Value("${app.ia.api-key:}") String apiKey,
                                   @Value("${open-ai-api-key:}") String gptKey,
                                   @Value("${app.ia.modelo:}") String modelo,
                                   @Value("${app.ia.timeout-segundos:10}") int timeoutSegundos,
                                   @Value("${app.ia.max-reintentos:1}") int maxReintentos,
                                   @Value("${app.ia.effort-general:}") String effortGeneral,
                                   @Value("${app.ia.effort-roadmap:}") String effortRoadmap,
                                   @Value("${app.ia.effort-asistente:}") String effortAsistente,
                                   @Value("${app.ia.anthropic.fallbacks:true}") boolean fallbacks,
                                   @Value("${app.ia.anthropic.url:}") String urlAnthropic,
                                   @Value("${app.ia.openai.url:}") String urlOpenAi,
                                   PlantillaProveedorIa plantilla,
                                   ObjectMapper objectMapper) {
        SeleccionProveedorIa seleccion = SeleccionProveedorIa.resolver(proveedor, apiKey, gptKey, modelo);
        Duration tiempoLimite = Duration.ofSeconds(Math.max(1, timeoutSegundos));
        ProveedorIa elegido = switch (seleccion.proveedor()) {
            case AnthropicProveedorIa.NOMBRE -> new AnthropicProveedorIa(
                    clienteAnthropic(seleccion.apiKey(), urlAnthropic, tiempoLimite, maxReintentos),
                    seleccion.modelo(), effort(effortRoadmap, effortGeneral, "medium"),
                    effort(effortAsistente, effortGeneral, "low"), fallbacks, objectMapper);
            case OpenAiProveedorIa.NOMBRE -> new OpenAiProveedorIa(restTemplate(tiempoLimite), urlOpenAi,
                    seleccion.apiKey(), seleccion.modelo(), objectMapper);
            default -> plantilla;
        };
        String detalle = "proveedor=" + elegido.nombre() + " modelo=" + elegido.modelo() + " timeoutSegundos="
                + tiempoLimite.toSeconds() + " motivo=\"" + seleccion.motivo() + "\"";
        if (seleccion.esPlantilla() && proveedor != null && !proveedor.isBlank()
                && !PlantillaProveedorIa.NOMBRE.equalsIgnoreCase(proveedor.trim())) {
            RegistroOperacion.warn(log, "ia", "seleccionar_proveedor", "plantilla_por_configuracion_incompleta", null, detalle);
        } else {
            RegistroOperacion.info(log, "ia", "seleccionar_proveedor", "ok", null, detalle);
        }
        return elegido;
    }

    /**
     * Hilos para las llamadas al proveedor: el servicio de IA espera el resultado con tiempo límite y, si
     * vence, sigue con la plantilla sin bloquear la petición (RNF-04)
     */
    @Bean(destroyMethod = "shutdownNow")
    public ExecutorService ejecutorIa() {
        return Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("ia-", 0).factory());
    }

    /** El específico, si no AI_EFFORT, si no el valor por defecto; los vacíos cuentan como no definidos */
    static String effort(String especifico, String general, String porDefecto) {
        if (especifico != null && !especifico.isBlank()) {
            return especifico.trim();
        }
        return general != null && !general.isBlank() ? general.trim() : porDefecto;
    }

    private static AnthropicClient clienteAnthropic(String apiKey, String url, Duration tiempoLimite, int maxReintentos) {
        AnthropicOkHttpClient.Builder cliente = AnthropicOkHttpClient.builder()
                .apiKey(apiKey)
                .timeout(tiempoLimite)
                .maxRetries(Math.max(0, maxReintentos));
        if (url != null && !url.isBlank()) {
            cliente.baseUrl(url.trim());
        }
        return cliente.build();
    }

    private static RestTemplate restTemplate(Duration tiempoLimite) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout((int) Math.min(tiempoLimite.toMillis(), 5000));
        fabrica.setReadTimeout((int) tiempoLimite.toMillis());
        return new RestTemplate(fabrica);
    }
}
