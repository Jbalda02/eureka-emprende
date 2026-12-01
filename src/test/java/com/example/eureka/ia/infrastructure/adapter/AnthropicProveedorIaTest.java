package com.example.eureka.ia.infrastructure.adapter;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.example.eureka.ia.domain.model.MensajeIa;
import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.ProveedorIaException;
import com.example.eureka.ia.domain.model.RespuestaProveedorIa;
import com.example.eureka.ia.domain.model.RolMensajeIa;
import com.example.eureka.ia.domain.model.SolicitudAsistenteIa;
import com.example.eureka.ia.domain.model.SolicitudRoadmapIa;
import com.example.eureka.ia.domain.model.TipoFallaIa;
import com.example.eureka.roadmap.domain.model.HitoRoadmap;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static com.example.eureka.ia.soporte.ContextosDePrueba.basico;
import static com.example.eureka.ia.soporte.ContextosDePrueba.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Adaptador de Anthropic con el SDK oficial contra un servidor HTTP local que imita la API de Messages:
 * nunca se contacta a Anthropic ni se usa una clave real. Verifica el cuerpo enviado (modelo, effort,
 * salida estructurada, fallbacks, sin thinking ni prefill), stop_reason y la cadena tipada de errores.
 */
class AnthropicProveedorIaTest {

    private final ObjectMapper json = new ObjectMapper();
    private HttpServer servidor;
    private AnthropicClient cliente;
    private final AtomicReference<String> cuerpoRecibido = new AtomicReference<>();
    private final AtomicReference<String> betaRecibida = new AtomicReference<>();
    private final AtomicReference<String> claveRecibida = new AtomicReference<>();
    private volatile int estado = 200;
    private volatile String respuesta = "{}";

    @BeforeEach
    void setUp() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        servidor.createContext("/", intercambio -> {
            cuerpoRecibido.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            betaRecibida.set(intercambio.getRequestHeaders().getFirst("anthropic-beta"));
            claveRecibida.set(intercambio.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes = respuesta.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(estado, bytes.length);
            intercambio.getResponseBody().write(bytes);
            intercambio.close();
        });
        servidor.start();
        cliente = AnthropicOkHttpClient.builder()
                .apiKey("clave-de-prueba")
                .baseUrl("http://127.0.0.1:" + servidor.getAddress().getPort())
                .maxRetries(0)
                .timeout(Duration.ofSeconds(5))
                .build();
    }

    @AfterEach
    void tearDown() {
        cliente.close();
        servidor.stop(0);
    }

    @Test
    void elRoadmapUsaSalidaEstructuradaEffortMediumYFallbacksSinThinking() throws Exception {
        String plan = json.writeValueAsString(new PlanRoadmapIa(List.of(new PlanRoadmapIa.Fase("Validación", "Validar",
                List.of(new PlanRoadmapIa.Tarea("Activar el QR", "Imprímelo", "QR_ACTIVO"))))));
        responder(200, mensaje(plan, "end_turn"));

        RespuestaProveedorIa<PlanRoadmapIa> r = adaptador(true).generarRoadmap(
                new SolicitudRoadmapIa(basico(), HitoRoadmap.paraIa()));

        assertThat(r.contenido().fases().get(0).tareas().get(0).hito()).isEqualTo("QR_ACTIVO");
        assertThat(r.modelo()).isEqualTo("claude-opus-5-5");
        assertThat(r.tokensEntrada()).isEqualTo(321L);
        assertThat(r.tokensSalida()).isEqualTo(123L);

        JsonNode enviado = json.readTree(cuerpoRecibido.get());
        assertThat(enviado.path("model").asText()).isEqualTo("claude-opus-5-5");
        assertThat(enviado.path("output_config").path("effort").asText()).isEqualTo("medium");
        assertThat(enviado.path("output_config").path("format").path("type").asText()).isEqualTo("json_schema");
        assertThat(enviado.path("output_config").path("format").path("schema").path("properties").has("fases")).isTrue();
        assertThat(enviado.path("fallbacks").asText()).isEqualTo("default");
        assertThat(enviado.has("thinking")).isFalse();
        assertThat(enviado.has("temperature")).isFalse();
        // Sin prefill: el último turno es del usuario
        JsonNode mensajes = enviado.path("messages");
        assertThat(mensajes.get(mensajes.size() - 1).path("role").asText()).isEqualTo("user");
        assertThat(betaRecibida.get()).contains("server-side-fallback-2026-07-01");
        // El SDK 3.15.0 envía la clave en Authorization: Bearer
        assertThat(claveRecibida.get()).isEqualTo("Bearer clave-de-prueba");
    }

    @Test
    void sinFallbacksNoSeEnviaElParametroNiLaBeta() throws Exception {
        responder(200, mensaje("Hola", "end_turn"));

        adaptador(false).responderAsistente(new SolicitudAsistenteIa(usuario(basico()), List.of(), "hola"));

        assertThat(json.readTree(cuerpoRecibido.get()).has("fallbacks")).isFalse();
        assertThat(betaRecibida.get()).isNull();
    }

    @Test
    void elAsistenteUsaEffortLowElHistorialYElContextoEnElSistema() throws Exception {
        responder(200, mensaje("Llevas 161 visualizaciones.", "end_turn"));

        RespuestaProveedorIa<String> r = adaptador(true).responderAsistente(new SolicitudAsistenteIa(usuario(basico()),
                List.of(new MensajeIa(RolMensajeIa.USUARIO, "hola"), new MensajeIa(RolMensajeIa.ASISTENTE, "¡Hola!")),
                "¿Cómo van mis visualizaciones?"));

        assertThat(r.contenido()).isEqualTo("Llevas 161 visualizaciones.");
        JsonNode enviado = json.readTree(cuerpoRecibido.get());
        assertThat(enviado.path("output_config").path("effort").asText()).isEqualTo("low");
        assertThat(enviado.path("output_config").has("format")).isFalse();
        assertThat(enviado.path("messages")).hasSize(3);
        assertThat(enviado.path("system").toString()).contains("Café del Campus").doesNotContain("@");
    }

    @Test
    void unRechazoDelModeloSeRevisaAntesDeLeerElContenido() {
        responder(200, mensaje("", "refusal"));

        assertThatThrownBy(() -> adaptador(true).responderAsistente(
                new SolicitudAsistenteIa(usuario(basico()), List.of(), "hola")))
                .isInstanceOfSatisfying(ProveedorIaException.class, e -> {
                    assertThat(e.getTipo()).isEqualTo(TipoFallaIa.RECHAZO);
                    assertThat(e.isReintentable()).isFalse();
                });
    }

    @Test
    void unRoadmapCortadoPorMaxTokensEsInvalido() {
        responder(200, mensaje("{\"fases\":[", "max_tokens"));

        assertThatThrownBy(() -> adaptador(true).generarRoadmap(new SolicitudRoadmapIa(basico(), HitoRoadmap.paraIa())))
                .isInstanceOfSatisfying(ProveedorIaException.class,
                        e -> assertThat(e.getTipo()).isEqualTo(TipoFallaIa.RESPUESTA_INVALIDA));
    }

    @Test
    void un429EsCuotaAgotadaYReintentable() {
        responder(429, error("rate_limit_error"));

        assertThatThrownBy(this::llamarAsistente).isInstanceOfSatisfying(ProveedorIaException.class, e -> {
            assertThat(e.getTipo()).isEqualTo(TipoFallaIa.CUOTA_AGOTADA);
            assertThat(e.isReintentable()).isTrue();
            assertThat(e.getMessage()).contains("HTTP 429").doesNotContain("clave-de-prueba");
        });
    }

    @Test
    void un529EsNoDisponibleYReintentable() {
        responder(529, error("overloaded_error"));

        assertThatThrownBy(this::llamarAsistente).isInstanceOfSatisfying(ProveedorIaException.class, e -> {
            assertThat(e.getTipo()).isEqualTo(TipoFallaIa.NO_DISPONIBLE);
            assertThat(e.isReintentable()).isTrue();
        });
    }

    @Test
    void un401EsDeConfiguracionYNoSeReintenta() {
        responder(401, error("authentication_error"));

        assertThatThrownBy(this::llamarAsistente).isInstanceOfSatisfying(ProveedorIaException.class, e -> {
            assertThat(e.getTipo()).isEqualTo(TipoFallaIa.CONFIGURACION);
            assertThat(e.isReintentable()).isFalse();
        });
    }

    @Test
    void un400EsSolicitudInvalidaYNoSeReintenta() {
        responder(400, error("invalid_request_error"));

        assertThatThrownBy(this::llamarAsistente).isInstanceOfSatisfying(ProveedorIaException.class, e -> {
            assertThat(e.getTipo()).isEqualTo(TipoFallaIa.SOLICITUD_INVALIDA);
            assertThat(e.isReintentable()).isFalse();
        });
    }

    @Test
    void unaFallaDeRedEsConexionYReintentable() {
        servidor.stop(0);

        assertThatThrownBy(this::llamarAsistente).isInstanceOfSatisfying(ProveedorIaException.class, e -> {
            assertThat(e.getTipo()).isEqualTo(TipoFallaIa.CONEXION);
            assertThat(e.isReintentable()).isTrue();
        });
    }

    private void llamarAsistente() {
        adaptador(true).responderAsistente(new SolicitudAsistenteIa(usuario(basico()), List.of(), "hola"));
    }

    private AnthropicProveedorIa adaptador(boolean fallbacks) {
        return new AnthropicProveedorIa(cliente, null, "medium", "low", fallbacks, json);
    }

    private void responder(int estado, String cuerpo) {
        this.estado = estado;
        this.respuesta = cuerpo;
    }

    private String mensaje(String texto, String stopReason) {
        try {
            String contenido = texto.isEmpty() ? "[]"
                    : "[{\"type\":\"text\",\"text\":" + json.writeValueAsString(texto) + "}]";
            return "{\"id\":\"msg_prueba\",\"type\":\"message\",\"role\":\"assistant\",\"model\":\"claude-opus-5-5\","
                    + "\"content\":" + contenido + ",\"stop_reason\":\"" + stopReason + "\",\"stop_sequence\":null,"
                    + "\"usage\":{\"input_tokens\":321,\"output_tokens\":123}}";
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String error(String tipo) {
        return "{\"type\":\"error\",\"error\":{\"type\":\"" + tipo + "\",\"message\":\"prueba\"},\"request_id\":\"req_prueba\"}";
    }
}
