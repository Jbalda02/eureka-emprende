package com.example.eureka.formulario.application.service;

import com.example.eureka.autoevaluacion.domain.model.Respuesta;
import com.example.eureka.autoevaluacion.port.out.IAutoevaluacionRepository;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.formulario.infrastructure.dto.response.OpcionRespuestaRequestDTO;
import com.example.eureka.formulario.port.out.IFormularioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/** Canal de origen de la valoración (RF-07, T4.4): QR con token, ENLACE sin token, null en la autoevaluación */
@ExtendWith(MockitoExtension.class)
class RespuestaManagerTest {

    @Mock
    private IAutoevaluacionRepository autoevaluacionRepository;
    @Mock
    private IFormularioRepository formularioRepository;

    private RespuestaManager manager;

    @BeforeEach
    void setUp() {
        manager = new RespuestaManager(autoevaluacionRepository, formularioRepository);
        when(formularioRepository.findByTipoFormularioNombre(anyString())).thenReturn(Optional.empty());
        when(autoevaluacionRepository.save(any(Respuesta.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void conTokenElCanalEsQr() {
        assertThat(cabecera("EVALUACION_SERVICIO", "3f0c2a8e-5b1d-4c7e-9a2f-6d8e1b4c7a90").getCanalOrigen())
                .isEqualTo("QR");
    }

    @Test
    void sinTokenOVacioElCanalEsEnlace() {
        assertThat(cabecera("EVALUACION_PRODUCTO", null).getCanalOrigen()).isEqualTo("ENLACE");
        assertThat(cabecera("EVALUACION_PRODUCTO", "  ").getCanalOrigen()).isEqualTo("ENLACE");
    }

    @Test
    void unaAutoevaluacionNoTieneCanal() {
        assertThat(cabecera("AUTOEVALUACION", null).getCanalOrigen()).isNull();
    }

    private Respuesta cabecera(String tipo, String token) {
        OpcionRespuestaRequestDTO dto = new OpcionRespuestaRequestDTO();
        dto.setTipoFormulario(tipo);
        dto.setTokenQr(token);
        return manager.obtenerRespuestaCabecera(dto, new Emprendimientos(), null, null).getCabeceraValoracion();
    }
}
