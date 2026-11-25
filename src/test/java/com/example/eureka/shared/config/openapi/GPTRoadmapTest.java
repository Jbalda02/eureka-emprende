package com.example.eureka.shared.config.openapi;

import com.example.eureka.consentimiento.domain.exception.ConsentimientoRequeridoException;
import com.example.eureka.consentimiento.domain.model.AlcanceConsentimiento;
import com.example.eureka.consentimiento.port.in.ConsentimientoIaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * El único adaptador que envía datos a la IA exige el consentimiento ANTES de contactar al proveedor
 * (RF-38, RNF-16) y deja log de cada uso (RNF-15).
 */
@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class GPTRoadmapTest {

    @Mock
    private ConsentimientoIaService consentimientoIaService;
    @Mock
    private RestTemplate restTemplate;

    private GPTRoadmap gptRoadmap;

    @BeforeEach
    void setUp() {
        gptRoadmap = new GPTRoadmap(consentimientoIaService);
        ReflectionTestUtils.setField(gptRoadmap, "restTemplate", restTemplate);
        ReflectionTestUtils.setField(gptRoadmap, "apiUrl", "https://proveedor.example/v1/chat");
        ReflectionTestUtils.setField(gptRoadmap, "apiKey", "clave-de-prueba");
    }

    @Test
    void sinConsentimientoNoSeContactaAlProveedor() {
        doThrow(new ConsentimientoRequeridoException()).when(consentimientoIaService)
                .exigirConsentimientoVigente(7, AlcanceConsentimiento.ROADMAP, "generar_roadmap");

        assertThatThrownBy(() -> gptRoadmap.generarRoadmap(7, "historia", "objetivo"))
                .isInstanceOf(ConsentimientoRequeridoException.class);

        verifyNoInteractions(restTemplate);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void conConsentimientoSeLlamaAlProveedorYSeRegistraElExito(CapturedOutput salida) {
        Map<String, Object> cuerpo = Map.of("choices", List.of(Map.of("message", Map.of("content", "[{\"fase\":\"Idea\"}]"))));
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(Map.class)))
                .thenReturn((ResponseEntity) ResponseEntity.ok(cuerpo));

        assertThat(gptRoadmap.generarRoadmap(7, "historia", "objetivo")).isEqualTo("[{\"fase\":\"Idea\"}]");
        assertThat(salida.getOut()).contains("modulo=ia operacion=generar_roadmap resultado=exito userId=7")
                .doesNotContain("clave-de-prueba");
    }

    @Test
    void unaFallaDelProveedorSeRegistraYSePropaga(CapturedOutput salida) {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(Map.class)))
                .thenThrow(new ResourceAccessException("tiempo agotado"));

        assertThatThrownBy(() -> gptRoadmap.generarRoadmap(7, "historia", "objetivo"))
                .isInstanceOf(ResourceAccessException.class);
        assertThat(salida.getOut()).contains("modulo=ia operacion=generar_roadmap resultado=error userId=7");
    }
}
