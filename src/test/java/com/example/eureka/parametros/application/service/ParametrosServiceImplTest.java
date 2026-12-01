package com.example.eureka.parametros.application.service;

import com.example.eureka.parametros.domain.model.ParametroSistema;
import com.example.eureka.parametros.domain.model.UmbralAutoevaluacion;
import com.example.eureka.parametros.infrastructure.dto.response.UmbralAutoevaluacionDTO;
import com.example.eureka.parametros.port.out.IParametroSistemaRepository;
import com.example.eureka.shared.exception.DatosInvalidosException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Umbral configurable de disparo (RF-11b, T4.8) */
@ExtendWith(MockitoExtension.class)
class ParametrosServiceImplTest {

    private static final Instant AHORA = Instant.parse("2026-11-29T15:20:00Z");

    @Mock
    private IParametroSistemaRepository repositorio;

    private ParametrosServiceImpl servicio;

    @BeforeEach
    void setUp() {
        servicio = new ParametrosServiceImpl(repositorio, Clock.fixed(AHORA, ZoneOffset.UTC));
    }

    @Test
    void leeElUmbralGuardado() {
        when(repositorio.findById(UmbralAutoevaluacion.CLAVE)).thenReturn(Optional.of(fila("2.5")));

        assertThat(servicio.umbralAutoevaluacion()).isEqualByComparingTo("2.5");
        assertThat(servicio.obtenerUmbral().umbral()).isEqualByComparingTo("2.5");
    }

    @Test
    void sinFilaUsaElValorPorDefecto() {
        when(repositorio.findById(UmbralAutoevaluacion.CLAVE)).thenReturn(Optional.empty());

        assertThat(servicio.umbralAutoevaluacion()).isEqualByComparingTo("2.0");
        UmbralAutoevaluacionDTO dto = servicio.obtenerUmbral();
        assertThat(dto.umbral()).isEqualByComparingTo("2.0");
        assertThat(dto.fechaActualizacion()).isNull();
    }

    @Test
    void unValorIlegibleOFueraDeRangoUsaElValorPorDefecto() {
        when(repositorio.findById(UmbralAutoevaluacion.CLAVE)).thenReturn(Optional.of(fila("abc")), Optional.of(fila("9.0")));

        assertThat(servicio.umbralAutoevaluacion()).isEqualByComparingTo("2.0");
        assertThat(servicio.umbralAutoevaluacion()).isEqualByComparingTo("2.0");
    }

    @Test
    void elAdministradorActualizaElUmbral() {
        ParametroSistema fila = fila("2.0");
        when(repositorio.findById(UmbralAutoevaluacion.CLAVE)).thenReturn(Optional.of(fila));
        when(repositorio.save(fila)).thenReturn(fila);

        UmbralAutoevaluacionDTO dto = servicio.actualizarUmbral(new BigDecimal("3.5"), 10);

        assertThat(fila.getValor()).isEqualTo("3.5");
        assertThat(fila.getIdUsuarioActualizacion()).isEqualTo(10);
        assertThat(dto.umbral()).isEqualByComparingTo("3.5");
        assertThat(dto.fechaActualizacion()).isEqualTo(AHORA);
        assertThat(dto.idUsuarioActualizacion()).isEqualTo(10);
    }

    @Test
    void unUmbralFueraDeRangoNoSeGuarda() {
        assertThatThrownBy(() -> servicio.actualizarUmbral(new BigDecimal("5.1"), 10))
                .isInstanceOf(DatosInvalidosException.class);
        verify(repositorio, never()).save(any());
    }

    private static ParametroSistema fila(String valor) {
        ParametroSistema fila = new ParametroSistema();
        fila.setClave(UmbralAutoevaluacion.CLAVE);
        fila.setValor(valor);
        return fila;
    }
}
