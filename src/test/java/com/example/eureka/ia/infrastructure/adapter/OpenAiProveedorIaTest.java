package com.example.eureka.ia.infrastructure.adapter;

import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.ProveedorIaException;
import com.example.eureka.ia.domain.model.RespuestaProveedorIa;
import com.example.eureka.ia.domain.model.SolicitudAsistenteIa;
import com.example.eureka.ia.domain.model.SolicitudRoadmapIa;
import com.example.eureka.ia.domain.model.TipoFallaIa;
import com.example.eureka.roadmap.domain.model.HitoRoadmap;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Map;

import static com.example.eureka.ia.soporte.ContextosDePrueba.basico;
import static com.example.eureka.ia.soporte.ContextosDePrueba.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Adaptador de OpenAI (la llamada que hacía GPTRoadmap) detrás del puerto; RestTemplate simulado */
@ExtendWith(MockitoExtension.class)
class OpenAiProveedorIaTest {

    @Mock
    private RestTemplate restTemplate;

    private OpenAiProveedorIa adaptador;

    @BeforeEach
    void setUp() {
        adaptador = new OpenAiProveedorIa(restTemplate, null, "clave-de-prueba", null, new ObjectMapper());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void elRoadmapPideJsonSchemaEstrictoConElModeloDeGptRoadmap() {
        String plan = "{\"fases\":[{\"nombre\":\"Idea\",\"objetivo\":\"o\",\"tareas\":[{\"titulo\":\"t\",\"descripcion\":\"d\",\"hito\":\"NINGUNO\"}]}]}";
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(Map.class)))
                .thenReturn((ResponseEntity) ResponseEntity.ok(respuesta(plan, "stop")));

        RespuestaProveedorIa<PlanRoadmapIa> r = adaptador.generarRoadmap(new SolicitudRoadmapIa(basico(), HitoRoadmap.paraIa()));

        assertThat(r.contenido().fases().get(0).nombre()).isEqualTo("Idea");
        assertThat(r.tokensEntrada()).isEqualTo(10L);
        ArgumentCaptor<HttpEntity> captor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(eq("https://api.openai.com/v1/chat/completions"), eq(HttpMethod.POST),
                captor.capture(), eq(Map.class));
        Map<String, Object> cuerpo = (Map<String, Object>) captor.getValue().getBody();
        assertThat(cuerpo).containsEntry("model", "gpt-4o-mini");
        assertThat((Map<String, Object>) cuerpo.get("response_format")).containsEntry("type", "json_schema");
        assertThat(captor.getValue().getHeaders().getFirst("Authorization")).isEqualTo("Bearer clave-de-prueba");
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void elAsistenteDevuelveElTexto() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(Map.class)))
                .thenReturn((ResponseEntity) ResponseEntity.ok(respuesta("Vas bien.", "stop")));

        assertThat(adaptador.responderAsistente(new SolicitudAsistenteIa(usuario(basico()), List.of(), "hola")).contenido())
                .isEqualTo("Vas bien.");
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void elFiltroDeContenidoEsUnRechazo() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(Map.class)))
                .thenReturn((ResponseEntity) ResponseEntity.ok(respuesta("", "content_filter")));

        assertThatThrownBy(this::llamar).isInstanceOfSatisfying(ProveedorIaException.class,
                e -> assertThat(e.getTipo()).isEqualTo(TipoFallaIa.RECHAZO));
    }

    @Test
    void un429EsCuotaAgotada() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(Map.class)))
                .thenThrow(HttpClientErrorException.create(HttpStatus.TOO_MANY_REQUESTS, "x", null, null, null));

        assertThatThrownBy(this::llamar).isInstanceOfSatisfying(ProveedorIaException.class, e -> {
            assertThat(e.getTipo()).isEqualTo(TipoFallaIa.CUOTA_AGOTADA);
            assertThat(e.isReintentable()).isTrue();
        });
    }

    @Test
    void un401EsConfiguracion() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(Map.class)))
                .thenThrow(HttpClientErrorException.create(HttpStatus.UNAUTHORIZED, "x", null, null, null));

        assertThatThrownBy(this::llamar).isInstanceOfSatisfying(ProveedorIaException.class,
                e -> assertThat(e.getTipo()).isEqualTo(TipoFallaIa.CONFIGURACION));
    }

    @Test
    void un500EsNoDisponibleYUnTimeoutEsTiempoAgotado() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(Map.class)))
                .thenThrow(HttpServerErrorException.create(HttpStatus.BAD_GATEWAY, "x", null, null, null))
                .thenThrow(new ResourceAccessException("lento", new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(this::llamar).isInstanceOfSatisfying(ProveedorIaException.class,
                e -> assertThat(e.getTipo()).isEqualTo(TipoFallaIa.NO_DISPONIBLE));
        assertThatThrownBy(this::llamar).isInstanceOfSatisfying(ProveedorIaException.class,
                e -> assertThat(e.getTipo()).isEqualTo(TipoFallaIa.TIEMPO_AGOTADO));
    }

    private void llamar() {
        adaptador.responderAsistente(new SolicitudAsistenteIa(usuario(basico()), List.of(), "hola"));
    }

    private static Map<String, Object> respuesta(String contenido, String finishReason) {
        return Map.of("model", "gpt-4o-mini",
                "choices", List.of(Map.of("finish_reason", finishReason, "message", Map.of("content", contenido))),
                "usage", Map.of("prompt_tokens", 10, "completion_tokens", 5));
    }
}
