package com.example.eureka.shared.logging;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    private String ejecutar(MockHttpServletRequest request, MockHttpServletResponse response) throws Exception {
        AtomicReference<String> enMdc = new AtomicReference<>();
        FilterChain cadena = (req, res) -> enMdc.set(MDC.get(CorrelationIdFilter.CLAVE_MDC));
        filter.doFilter(request, response, cadena);
        return enMdc.get();
    }

    @Test
    void generaUnIdentificadorSiLaPeticionNoTraeUno() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        String id = ejecutar(new MockHttpServletRequest(), response);

        assertThat(id).matches("[0-9a-f-]{36}");
        assertThat(response.getHeader(CorrelationIdFilter.CABECERA)).isEqualTo(id);
        assertThat(MDC.get(CorrelationIdFilter.CLAVE_MDC)).as("se limpia al terminar la petición").isNull();
    }

    @Test
    void reutilizaElIdentificadorRecibidoSiTieneUnFormatoSeguro() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(CorrelationIdFilter.CABECERA, "frontend-123");

        assertThat(ejecutar(request, new MockHttpServletResponse())).isEqualTo("frontend-123");
    }

    @Test
    void reemplazaUnIdentificadorConCaracteresPeligrosos() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(CorrelationIdFilter.CABECERA, "abc\nresultado=exito");

        assertThat(ejecutar(request, new MockHttpServletResponse())).matches("[0-9a-f-]{36}");
    }
}
