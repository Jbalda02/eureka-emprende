package com.example.eureka.notificacion.application.service;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.auth.port.out.IUserRepository;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.notificacion.domain.Notificacion;
import com.example.eureka.notificacion.domain.TipoNotificacion;
import com.example.eureka.notificacion.port.out.INotificacionRepository;
import com.example.eureka.notificacion.port.out.ITipoNotificacionRepository;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.solicitudes.port.out.ISolicitudAprobacionRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Una notificación solo la ve su destinatario o un ADMINISTRADOR (RNF-03, IDOR) */
@ExtendWith(MockitoExtension.class)
class NotificacionServiceImplTest {

    @Mock
    private INotificacionRepository notificaciones;
    @Mock
    private ITipoNotificacionRepository tipos;
    @Mock
    private IUserRepository usuarios;
    @Mock
    private IEmprendimientosRepository emprendimientos;
    @Mock
    private ISolicitudAprobacionRepository solicitudes;

    private NotificacionServiceImpl servicio;

    @BeforeEach
    void setUp() {
        servicio = new NotificacionServiceImpl(notificaciones, tipos, usuarios, emprendimientos, solicitudes);
    }

    @Test
    void elDestinatarioVeSuNotificacion() {
        when(notificaciones.findById(5)).thenReturn(Optional.of(notificacionDe(7)));

        assertThat(servicio.obtenerNotificacionDeUsuario(5, 7, false).getTitulo()).isEqualTo("Aprobada");
    }

    @Test
    void unAdministradorVeCualquierNotificacion() {
        when(notificaciones.findById(5)).thenReturn(Optional.of(notificacionDe(7)));

        assertThat(servicio.obtenerNotificacionDeUsuario(5, 2, true).getId()).isEqualTo(5);
    }

    @Test
    void otroUsuarioRecibe403() {
        when(notificaciones.findById(5)).thenReturn(Optional.of(notificacionDe(7)));

        assertThatThrownBy(() -> servicio.obtenerNotificacionDeUsuario(5, 9, false))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void unaNotificacionInexistenteDevuelve404EnLugarDeUnCuerpoVacio() {
        when(notificaciones.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.obtenerNotificacionDeUsuario(99, 7, false))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void marcarComoLeidaLaDeOtroUsuarioDevuelve403() {
        when(notificaciones.findById(5)).thenReturn(Optional.of(notificacionDe(7)));

        assertThatThrownBy(() -> servicio.marcarComoLeida(5, 9)).isInstanceOf(AccesoDenegadoException.class);
        verify(notificaciones, never()).marcarComoLeida(any(), any());
    }

    private static Notificacion notificacionDe(int idUsuario) {
        Usuarios destinatario = new Usuarios();
        destinatario.setId(idUsuario);
        TipoNotificacion tipo = new TipoNotificacion();
        tipo.setNombre("Solicitud aprobada");
        return Notificacion.builder().id(5).usuario(destinatario).tipoNotificacion(tipo).titulo("Aprobada").build();
    }
}
