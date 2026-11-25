package com.example.eureka.shared.config.openapi;

import com.example.eureka.consentimiento.domain.model.AlcanceConsentimiento;
import com.example.eureka.consentimiento.port.in.ConsentimientoIaService;
import com.example.eureka.shared.logging.RegistroOperacion;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

/**
 * Único punto del backend que envía datos a un proveedor externo de IA (hoy, OpenAI). Antes de cualquier
 * envío exige el consentimiento vigente del dueño de los datos (RF-38, RNF-16): sin él lanza 403
 * CONSENTIMIENTO_REQUERIDO y no contacta al proveedor. Todo uso nuevo de IA debe pasar por aquí o por el
 * mismo control.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GPTRoadmap {

    static final String OPERACION = "generar_roadmap";

    private final RestTemplate restTemplate = new RestTemplate();
    private final ConsentimientoIaService consentimientoIaService;

    @Value("${open-ai-api-key:}")
    private String apiKey;

    @Value("${open-ai-api-url:}")
    private String apiUrl;

    /**
     * @param idUsuarioTitular dueño del emprendimiento cuyos datos (historia y objetivo) se envían
     */
    public String generarRoadmap(Integer idUsuarioTitular, String historia, String objetivo) {
        // RF-38 / RNF-16: el control va ANTES de armar la petición; si falla, no sale ningún dato
        consentimientoIaService.exigirConsentimientoVigente(idUsuarioTitular, AlcanceConsentimiento.ROADMAP, OPERACION);
        try {
            String contenido = llamarProveedor(historia, objetivo);
            RegistroOperacion.info(log, "ia", OPERACION, "exito", idUsuarioTitular);
            return contenido;
        } catch (RuntimeException e) {
            RegistroOperacion.error(log, "ia", OPERACION, "error", idUsuarioTitular, e);
            throw e;
        }
    }

    @SuppressWarnings("unchecked")
    private String llamarProveedor(String historia, String objetivo) {
        String prompt = """
    Genera un roadmap de 5 fases para un emprendimiento.
    Fases: Idea, Validación, Planificación, Desarrollo, Lanzamiento.

    Por cada fase genera de 1 a 6 ideas breves y accionables.

    Historia: %s
    Objetivo: %s

    Responde exclusivamente en JSON con el formato EXACTO:
    [
        {"fase": "Idea", "ideas": ["Idea 1", "Idea 2", "..."]},
        {"fase": "Validación", "ideas": ["Idea 1", "Idea 2", "..."]},
        {"fase": "Planificación", "ideas": ["Idea 1", "Idea 2", "..."]},
        {"fase": "Desarrollo", "ideas": ["Idea 1", "Idea 2", "..."]},
        {"fase": "Lanzamiento", "ideas": ["Idea 1", "Idea 2", "..."]}
    ]

    No agregues texto fuera del JSON.
    """.formatted(historia, objetivo);


        Map<String, Object> request = Map.of(
                "model", "gpt-4o-mini",
                "messages", List.of(
                        Map.of("role", "user", "content", prompt)
                )
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + apiKey);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, headers);

        ResponseEntity<Map> response = restTemplate.exchange(
                apiUrl,
                HttpMethod.POST,
                entity,
                Map.class
        );

        Map<String, Object> body = response.getBody();
        List<Map<String, Object>> choices = (List<Map<String, Object>>) body.get("choices");
        Map<String, Object> firstChoice = choices.get(0);
        Map<String, Object> message = (Map<String, Object>) firstChoice.get("message");
        return (String) message.get("content");
    }
}
