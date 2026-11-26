package com.example.eureka.solicitudes.port.out;

import com.example.eureka.solicitudes.domain.model.EstadoSolicitudConverter;
import com.example.eureka.solicitudes.domain.model.SolicitudAprobacion;
import com.example.eureka.solicitudes.domain.model.SolicitudAprobacion.EstadoSolicitud;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.withSettings;

/**
 * Las búsquedas por estado incluyen el valor heredado 'REVISION' cuando se pide EN_REVISION (la solicitud
 * 5 de la base) y nunca lo mezclan con los demás estados
 */
class SolicitudesPorEstadoTest {

    private ISolicitudAprobacionRepository repositorio;

    @BeforeEach
    void setUp() {
        repositorio = mock(ISolicitudAprobacionRepository.class, withSettings().defaultAnswer(CALLS_REAL_METHODS));
        doReturn(new PageImpl<SolicitudAprobacion>(List.of()))
                .when(repositorio).buscarPorValoresDeEstado(any(), any());
    }

    @Test
    void enRevisionIncluyeElValorHeredado() {
        repositorio.findByEstadoSolicitudOrderByFechaSolicitudAsc(EstadoSolicitud.EN_REVISION, PageRequest.of(0, 10));

        assertThat(valoresConsultados()).containsExactlyInAnyOrder("EN_REVISION", "REVISION");
    }

    @Test
    void losDemasEstadosSoloBuscanSuNombreCanonico() {
        repositorio.findByEstadoSolicitudOrderByFechaSolicitudAsc(EstadoSolicitud.PENDIENTE, PageRequest.of(0, 10));

        assertThat(valoresConsultados()).containsExactly("PENDIENTE");
    }

    @Test
    void conservaLaPaginaPeroNoElOrdenDelCliente() {
        repositorio.findByEstadoSolicitudOrderByFechaSolicitudAsc(EstadoSolicitud.PENDIENTE,
                PageRequest.of(2, 5, Sort.by("fechaSolicitud")));

        ArgumentCaptor<Pageable> pagina = ArgumentCaptor.forClass(Pageable.class);
        verify(repositorio).buscarPorValoresDeEstado(any(), pagina.capture());
        assertThat(pagina.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pagina.getValue().getPageSize()).isEqualTo(5);
        // La consulta nativa ordena por fecha_solicitud; "fechaSolicitud" no es una columna
        assertThat(pagina.getValue().getSort().isUnsorted()).isTrue();
    }

    @Test
    void cadaEstadoTieneSusValoresEnBase() {
        for (EstadoSolicitud estado : EstadoSolicitud.values()) {
            List<String> valores = EstadoSolicitudConverter.valoresEnBase(estado);
            assertThat(valores).first().isEqualTo(estado.name());
            assertThat(valores).allSatisfy(valor ->
                    assertThat(new EstadoSolicitudConverter().convertToEntityAttribute(valor)).isEqualTo(estado));
        }
    }

    @SuppressWarnings("unchecked")
    private Collection<String> valoresConsultados() {
        ArgumentCaptor<Collection<String>> valores = ArgumentCaptor.forClass(Collection.class);
        verify(repositorio).buscarPorValoresDeEstado(valores.capture(), any());
        return valores.getValue();
    }
}
