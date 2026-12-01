package com.example.eureka.ia.infrastructure.adapter;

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
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Adaptador de OpenAI (Chat Completions), la llamada que antes hacía GPTRoadmap, ahora detrás del puerto
 * (RF-32). El roadmap pide salida estructurada (response_format json_schema estricto) con el mismo
 * esquema que Anthropic. El modelo por defecto es el que usaba GPTRoadmap (gpt-4o-mini). AI_EFFORT no se
 * envía: gpt-4o-mini no es un modelo de razonamiento y lo rechazaría.
 */
public class OpenAiProveedorIa implements ProveedorIa {

    public static final String NOMBRE = "openai";
    public static final String MODELO_POR_DEFECTO = "gpt-4o-mini";
    public static final String URL_POR_DEFECTO = "https://api.openai.com/v1/chat/completions";

    private final RestTemplate restTemplate;
    private final String url;
    private final String apiKey;
    private final String modelo;
    private final ObjectMapper objectMapper;

    public OpenAiProveedorIa(RestTemplate restTemplate, String url, String apiKey, String modelo,
                             ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.url = url == null || url.isBlank() ? URL_POR_DEFECTO : url.trim();
        this.apiKey = apiKey;
        this.modelo = modelo == null || modelo.isBlank() ? MODELO_POR_DEFECTO : modelo.trim();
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

    @Override
    public RespuestaProveedorIa<PlanRoadmapIa> generarRoadmap(SolicitudRoadmapIa solicitud) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("model", modelo);
        cuerpo.put("messages", List.of(
                Map.of("role", "system", "content", PromptsIa.SISTEMA_ROADMAP),
                Map.of("role", "user", "content", PromptsIa.solicitudRoadmap(solicitud))));
        cuerpo.put("response_format", Map.of("type", "json_schema", "json_schema", Map.of(
                "name", EsquemaRoadmapIa.NOMBRE, "strict", true,
                "schema", EsquemaRoadmapIa.esquema(solicitud.hitos()))));
        Respuesta respuesta = llamar(cuerpo);
        try {
            PlanRoadmapIa plan = objectMapper.readValue(respuesta.texto(), PlanRoadmapIa.class);
            return new RespuestaProveedorIa<>(plan, respuesta.modelo(), respuesta.tokensEntrada(), respuesta.tokensSalida());
        } catch (Exception e) {
            throw new ProveedorIaException(TipoFallaIa.RESPUESTA_INVALIDA, false,
                    "La salida estructurada no coincide con el esquema del roadmap", e);
        }
    }

    @Override
    public RespuestaProveedorIa<String> responderAsistente(SolicitudAsistenteIa solicitud) {
        List<Map<String, Object>> mensajes = new ArrayList<>();
        mensajes.add(Map.of("role", "system", "content", PromptsIa.sistemaAsistente(solicitud.contexto())));
        for (MensajeIa mensaje : PromptsIa.historialAlternado(solicitud.historial())) {
            mensajes.add(Map.of("role", mensaje.rol() == RolMensajeIa.USUARIO ? "user" : "assistant",
                    "content", mensaje.contenido()));
        }
        mensajes.add(Map.of("role", "user", "content", solicitud.pregunta()));
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("model", modelo);
        cuerpo.put("messages", mensajes);
        Respuesta respuesta = llamar(cuerpo);
        return new RespuestaProveedorIa<>(respuesta.texto(), respuesta.modelo(), respuesta.tokensEntrada(),
                respuesta.tokensSalida());
    }

    private record Respuesta(String texto, String modelo, Long tokensEntrada, Long tokensSalida) {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Respuesta llamar(Map<String, Object> cuerpo) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);
        ResponseEntity<Map> http;
        try {
            http = restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(cuerpo, headers), Map.class);
        } catch (HttpClientErrorException e) {
            int status = e.getStatusCode().value();
            TipoFallaIa tipo = switch (status) {
                case 401, 403, 404 -> TipoFallaIa.CONFIGURACION;
                case 429 -> TipoFallaIa.CUOTA_AGOTADA;
                default -> TipoFallaIa.SOLICITUD_INVALIDA;
            };
            throw new ProveedorIaException(tipo, status == 429 || status == 408 || status == 409, "HTTP " + status, e);
        } catch (HttpServerErrorException e) {
            throw new ProveedorIaException(TipoFallaIa.NO_DISPONIBLE, true, "HTTP " + e.getStatusCode().value(), e);
        } catch (ResourceAccessException e) {
            TipoFallaIa tipo = e.getCause() instanceof SocketTimeoutException ? TipoFallaIa.TIEMPO_AGOTADO : TipoFallaIa.CONEXION;
            throw new ProveedorIaException(tipo, true, "Falla de red con el proveedor", e);
        } catch (RestClientException e) {
            throw new ProveedorIaException(TipoFallaIa.ERROR_INESPERADO, false, "Error del cliente HTTP", e);
        }
        Map<String, Object> body = http.getBody();
        try {
            Map<String, Object> eleccion = ((List<Map<String, Object>>) body.get("choices")).get(0);
            Map<String, Object> mensaje = (Map<String, Object>) eleccion.get("message");
            Object negativa = mensaje.get("refusal");
            if ("content_filter".equals(eleccion.get("finish_reason")) || (negativa != null && !negativa.toString().isBlank())) {
                throw new ProveedorIaException(TipoFallaIa.RECHAZO, false, "El modelo declinó responder");
            }
            if ("length".equals(eleccion.get("finish_reason")) && cuerpo.containsKey("response_format")) {
                throw new ProveedorIaException(TipoFallaIa.RESPUESTA_INVALIDA, false, "La respuesta se cortó por longitud");
            }
            Object contenido = mensaje.get("content");
            if (contenido == null || contenido.toString().isBlank()) {
                throw new ProveedorIaException(TipoFallaIa.RESPUESTA_INVALIDA, false, "Respuesta sin texto");
            }
            Map<String, Object> uso = (Map<String, Object>) body.get("usage");
            Object modeloRespuesta = body.get("model");
            return new Respuesta(contenido.toString().trim(),
                    modeloRespuesta == null ? modelo : modeloRespuesta.toString(),
                    numero(uso, "prompt_tokens"), numero(uso, "completion_tokens"));
        } catch (ProveedorIaException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ProveedorIaException(TipoFallaIa.RESPUESTA_INVALIDA, false, "Respuesta con un formato inesperado", e);
        }
    }

    private static Long numero(Map<String, Object> mapa, String clave) {
        Object valor = mapa == null ? null : mapa.get(clave);
        return valor instanceof Number n ? n.longValue() : null;
    }
}
