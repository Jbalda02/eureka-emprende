package com.example.eureka.ia.infrastructure.adapter;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.BadRequestException;
import com.anthropic.errors.InternalServerException;
import com.anthropic.errors.NotFoundException;
import com.anthropic.errors.PaymentRequiredException;
import com.anthropic.errors.PermissionDeniedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.errors.UnprocessableEntityException;
import com.anthropic.models.messages.JsonOutputFormat;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.TextBlock;
import com.example.eureka.ia.domain.model.MensajeIa;
import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.ProveedorIaException;
import com.example.eureka.ia.domain.model.RespuestaProveedorIa;
import com.example.eureka.ia.domain.model.RolMensajeIa;
import com.example.eureka.ia.domain.model.SolicitudAsistenteIa;
import com.example.eureka.ia.domain.model.SolicitudRoadmapIa;
import com.example.eureka.ia.domain.model.TipoFallaIa;
import com.example.eureka.ia.domain.service.EsquemaRoadmapIa;
import com.example.eureka.ia.domain.service.PromptsIa;
import com.example.eureka.ia.port.out.ProveedorIa;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Adaptador de Anthropic con el SDK oficial de Java (com.anthropic:anthropic-java). Modelo por defecto
 * claude-opus-5-5: el thinking es adaptativo y no se puede desactivar, así que no se envía; la
 * profundidad se controla con output_config.effort (low en el chat, medium en el roadmap). No hay prefill:
 * el roadmap usa salida estructurada (output_config.format con el esquema de {@link EsquemaRoadmapIa}).
 * <p>
 * Antes de leer el contenido se revisa stop_reason (incluido "refusal"). Los errores se clasifican con la
 * cadena tipada del SDK: 429, 5xx y red son reintentables (el SDK ya los reintenta AI_MAX_REINTENTOS
 * veces); 400, 401, 403 y 404 no. Con {@code fallbacks} activado se envía el parámetro server-side
 * {@code "fallbacks": "default"} (beta server-side-fallback-2026-07-01): si los clasificadores del modelo
 * declinan, el servidor de Anthropic reintenta en el modelo de respaldo recomendado.
 */
public class AnthropicProveedorIa implements ProveedorIa, AutoCloseable {

    public static final String NOMBRE = "anthropic";
    public static final String MODELO_POR_DEFECTO = "claude-opus-5-5";
    static final String BETA_FALLBACKS = "server-side-fallback-2026-07-01";
    static final long MAX_TOKENS_ROADMAP = 16000L;
    static final long MAX_TOKENS_ASISTENTE = 4000L;
    private static final String SIN_CUPO_DE_GASTO = "enforced_spend_limit_reached";

    private final AnthropicClient cliente;
    private final String modelo;
    private final OutputConfig.Effort effortRoadmap;
    private final OutputConfig.Effort effortAsistente;
    private final boolean fallbacks;
    private final ObjectMapper objectMapper;

    public AnthropicProveedorIa(AnthropicClient cliente, String modelo, String effortRoadmap, String effortAsistente,
                                boolean fallbacks, ObjectMapper objectMapper) {
        this.cliente = cliente;
        this.modelo = modelo == null || modelo.isBlank() ? MODELO_POR_DEFECTO : modelo.trim();
        this.effortRoadmap = OutputConfig.Effort.of(effortRoadmap == null || effortRoadmap.isBlank() ? "medium" : effortRoadmap.trim().toLowerCase());
        this.effortAsistente = OutputConfig.Effort.of(effortAsistente == null || effortAsistente.isBlank() ? "low" : effortAsistente.trim().toLowerCase());
        this.fallbacks = fallbacks;
        this.objectMapper = objectMapper;
    }

    @Override
    public String nombre() {
        return NOMBRE;
    }

    @Override
    public String modelo() {
        return modelo;
    }

    @Override
    public boolean esExterno() {
        return true;
    }

    /** Libera las conexiones del cliente al apagar la aplicación */
    @Override
    public void close() {
        cliente.close();
    }

    @Override
    public RespuestaProveedorIa<PlanRoadmapIa> generarRoadmap(SolicitudRoadmapIa solicitud) {
        JsonOutputFormat.Schema.Builder esquema = JsonOutputFormat.Schema.builder();
        for (Map.Entry<String, Object> propiedad : EsquemaRoadmapIa.esquema(solicitud.hitos()).entrySet()) {
            esquema.putAdditionalProperty(propiedad.getKey(), JsonValue.from(propiedad.getValue()));
        }
        MessageCreateParams.Builder parametros = MessageCreateParams.builder()
                .model(modelo)
                .maxTokens(MAX_TOKENS_ROADMAP)
                .system(PromptsIa.SISTEMA_ROADMAP)
                .outputConfig(OutputConfig.builder()
                        .effort(effortRoadmap)
                        .format(JsonOutputFormat.builder().schema(esquema.build()).build())
                        .build())
                .addUserMessage(PromptsIa.solicitudRoadmap(solicitud));
        Message respuesta = crear(parametros);
        String json = texto(respuesta, true);
        try {
            PlanRoadmapIa plan = objectMapper.readValue(json, PlanRoadmapIa.class);
            return new RespuestaProveedorIa<>(plan, modeloDe(respuesta), tokensEntrada(respuesta), tokensSalida(respuesta));
        } catch (Exception e) {
            throw new ProveedorIaException(TipoFallaIa.RESPUESTA_INVALIDA, false,
                    "La salida estructurada no coincide con el esquema del roadmap", e);
        }
    }

    @Override
    public RespuestaProveedorIa<String> responderAsistente(SolicitudAsistenteIa solicitud) {
        MessageCreateParams.Builder parametros = MessageCreateParams.builder()
                .model(modelo)
                .maxTokens(MAX_TOKENS_ASISTENTE)
                .system(PromptsIa.sistemaAsistente(solicitud.contexto()))
                .outputConfig(OutputConfig.builder().effort(effortAsistente).build());
        for (MensajeIa mensaje : PromptsIa.historialAlternado(solicitud.historial())) {
            if (mensaje.rol() == RolMensajeIa.USUARIO) {
                parametros.addUserMessage(mensaje.contenido());
            } else {
                parametros.addAssistantMessage(mensaje.contenido());
            }
        }
        parametros.addUserMessage(solicitud.pregunta());
        Message respuesta = crear(parametros);
        return new RespuestaProveedorIa<>(texto(respuesta, false), modeloDe(respuesta), tokensEntrada(respuesta),
                tokensSalida(respuesta));
    }

    // ---------------------------------------------------------------- llamada y errores

    private Message crear(MessageCreateParams.Builder parametros) {
        if (fallbacks) {
            parametros.putAdditionalHeader("anthropic-beta", BETA_FALLBACKS);
            parametros.putAdditionalBodyProperty("fallbacks", JsonValue.from("default"));
        }
        try {
            return cliente.messages().create(parametros.build());
        } catch (UnauthorizedException | PermissionDeniedException | PaymentRequiredException e) {
            throw falla(TipoFallaIa.CONFIGURACION, false, e);
        } catch (NotFoundException e) {
            // Modelo inexistente o no disponible para la cuenta
            throw falla(TipoFallaIa.CONFIGURACION, false, e);
        } catch (BadRequestException | UnprocessableEntityException e) {
            throw falla(TipoFallaIa.SOLICITUD_INVALIDA, false, e);
        } catch (RateLimitException e) {
            boolean topeDeGasto = e.errorCode().filter(SIN_CUPO_DE_GASTO::equals).isPresent();
            throw falla(TipoFallaIa.CUOTA_AGOTADA, !topeDeGasto, e);
        } catch (InternalServerException e) {
            throw falla(TipoFallaIa.NO_DISPONIBLE, true, e);
        } catch (AnthropicServiceException e) {
            throw falla(TipoFallaIa.NO_DISPONIBLE, e.statusCode() == 408 || e.statusCode() == 409, e);
        } catch (AnthropicIoException e) {
            throw new ProveedorIaException(TipoFallaIa.CONEXION, true, "Falla de red con el proveedor", e);
        } catch (AnthropicException e) {
            throw new ProveedorIaException(TipoFallaIa.ERROR_INESPERADO, false, "Error del SDK de Anthropic", e);
        }
    }

    /** Solo estado HTTP, tipo de error e id de la solicitud: nunca el cuerpo enviado ni la clave */
    private static ProveedorIaException falla(TipoFallaIa tipo, boolean reintentable, AnthropicServiceException e) {
        String detalle = "HTTP " + e.statusCode()
                + e.errorType().map(t -> " tipo=" + t).orElse("")
                + e.requestId().map(id -> " requestId=" + id).orElse("");
        return new ProveedorIaException(tipo, reintentable, detalle, e);
    }

    /** Revisa stop_reason antes de leer el contenido */
    private static String texto(Message respuesta, boolean estructurado) {
        StopReason motivo = respuesta.stopReason().orElse(null);
        if (StopReason.REFUSAL.equals(motivo)) {
            String categoria = respuesta.stopDetails().flatMap(d -> d.category()).map(Object::toString).orElse("-");
            throw new ProveedorIaException(TipoFallaIa.RECHAZO, false, "El modelo declinó responder (categoria=" + categoria + ")");
        }
        if (StopReason.MODEL_CONTEXT_WINDOW_EXCEEDED.equals(motivo)) {
            throw new ProveedorIaException(TipoFallaIa.SOLICITUD_INVALIDA, false, "La solicitud excede el contexto del modelo");
        }
        if (estructurado && StopReason.MAX_TOKENS.equals(motivo)) {
            throw new ProveedorIaException(TipoFallaIa.RESPUESTA_INVALIDA, false, "La respuesta se cortó por max_tokens");
        }
        String texto = respuesta.content().stream()
                .flatMap(bloque -> bloque.text().stream())
                .map(TextBlock::text)
                .collect(Collectors.joining());
        if (texto.isBlank()) {
            throw new ProveedorIaException(TipoFallaIa.RESPUESTA_INVALIDA, false,
                    "Respuesta sin texto (stop_reason=" + (motivo == null ? "-" : motivo) + ")");
        }
        return texto.trim();
    }

    private String modeloDe(Message respuesta) {
        try {
            return respuesta.model().asString();
        } catch (RuntimeException e) {
            return modelo;
        }
    }

    private static Long tokensEntrada(Message respuesta) {
        try {
            return respuesta.usage().inputTokens();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Long tokensSalida(Message respuesta) {
        try {
            return respuesta.usage().outputTokens();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
