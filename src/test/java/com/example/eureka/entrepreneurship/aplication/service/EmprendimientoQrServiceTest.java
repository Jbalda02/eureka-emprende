package com.example.eureka.entrepreneurship.aplication.service;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.entrepreneurship.domain.model.EmprendimientoQr;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.domain.model.EstadoQr;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientoQrRepository;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.util.CustomUserDetails;
import com.example.eureka.solicitudes.port.out.ISolicitudAprobacionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * QR permanente (RF-06). Portada de la prueba de la rama feature/qr-valoracion y ampliada con el
 * control de propiedad (dueño o ADMINISTRADOR) y los códigos del proyecto. El emprendimiento 1 es del
 * usuario 7; el 99 es otro emprendedor y el 2, un administrador.
 */
@ExtendWith(MockitoExtension.class)
class EmprendimientoQrServiceTest {

    private static final String TOKEN = "3f0c2a8e-5b1d-4c7e-9a2f-6d8e1b4c7a90";

    @Mock
    private IEmprendimientoQrRepository qrRepository;
    @Mock
    private IEmprendimientosRepository emprendimientosRepository;
    @Mock
    private ISolicitudAprobacionRepository solicitudRepository;

    private EmprendimientoQrServiceImpl qrService;

    @BeforeEach
    void setUp() {
        qrService = new EmprendimientoQrServiceImpl(qrRepository,
                new AccesoEmprendimientos(emprendimientosRepository, solicitudRepository));
    }

    // ------------------------------------------------------------------ obtener

    @Test
    void conservaElTokenExistenteParaUnEmprendimientoPublicado() {
        Emprendimientos emprendimiento = emprendimiento("PUBLICADO");
        when(emprendimientosRepository.findById(1)).thenReturn(Optional.of(emprendimiento));
        when(qrRepository.findByEmprendimientoId(1)).thenReturn(Optional.of(qr(emprendimiento)));

        assertThat(qrService.obtenerToken(1, sesion(7, "EMPRENDEDOR"))).isEqualTo(TOKEN);
        assertThat(qrService.obtenerToken(1, sesion(7, "EMPRENDEDOR"))).isEqualTo(TOKEN);
        verify(qrRepository, never()).save(any());
        verify(qrRepository, never()).insertarSiNoExiste(anyInt(), anyString());
    }

    @Test
    void unAdministradorObtieneElQrDeCualquierEmprendimiento() {
        Emprendimientos emprendimiento = emprendimiento("PUBLICADO");
        when(emprendimientosRepository.findById(1)).thenReturn(Optional.of(emprendimiento));
        when(qrRepository.findByEmprendimientoId(1)).thenReturn(Optional.of(qr(emprendimiento)));

        assertThat(qrService.obtenerToken(1, sesion(2, "ADMINISTRADOR"))).isEqualTo(TOKEN);
    }

    @Test
    void otroEmprendedorNoObtieneElQr() {
        when(emprendimientosRepository.findById(1)).thenReturn(Optional.of(emprendimiento("PUBLICADO")));

        assertThatThrownBy(() -> qrService.obtenerToken(1, sesion(99, "EMPRENDEDOR")))
                .isInstanceOf(AccesoDenegadoException.class);
        verify(qrRepository, never()).findByEmprendimientoId(any());
    }

    @Test
    void sinSesionNoObtieneElQr() {
        assertThatThrownBy(() -> qrService.obtenerToken(1, null)).isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void unEmprendimientoInexistenteDa404() {
        when(emprendimientosRepository.findById(5)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> qrService.obtenerToken(5, sesion(7, "EMPRENDEDOR")))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void unEmprendimientoNoPublicadoDa410AunqueSeaDelDueno() {
        when(emprendimientosRepository.findById(1)).thenReturn(Optional.of(emprendimiento("BORRADOR")));

        assertQrNoDisponible(() -> qrService.obtenerToken(1, sesion(7, "EMPRENDEDOR")));
        verify(qrRepository, never()).findByEmprendimientoId(any());
    }

    @Test
    void unQrSuspendidoDa410AlObtenerlo() {
        Emprendimientos emprendimiento = emprendimiento("PUBLICADO");
        EmprendimientoQr qr = qr(emprendimiento);
        qr.setEstadoQr(EstadoQr.SUSPENDIDO);
        when(emprendimientosRepository.findById(1)).thenReturn(Optional.of(emprendimiento));
        when(qrRepository.findByEmprendimientoId(1)).thenReturn(Optional.of(qr));

        assertQrNoDisponible(() -> qrService.obtenerToken(1, sesion(7, "EMPRENDEDOR")));
    }

    @Test
    void unPublicadoSinQrRecibeUnoNuevo() {
        Emprendimientos emprendimiento = emprendimiento("PUBLICADO");
        when(emprendimientosRepository.findById(1)).thenReturn(Optional.of(emprendimiento));
        when(qrRepository.findByEmprendimientoId(1)).thenReturn(Optional.empty(), Optional.of(qr(emprendimiento)));
        when(qrRepository.insertarSiNoExiste(eq(1), anyString())).thenReturn(1);

        assertThat(qrService.obtenerToken(1, sesion(7, "EMPRENDEDOR"))).isEqualTo(TOKEN);
        verify(qrRepository).insertarSiNoExiste(eq(1), anyString());
    }

    // ------------------------------------------------------------------ resolver

    @Test
    void resuelveUnTokenActivoDeUnEmprendimientoPublicado() {
        when(qrRepository.findByTokenPublico(TOKEN)).thenReturn(Optional.of(qr(emprendimiento("PUBLICADO"))));

        assertThat(qrService.resolverToken(TOKEN)).isEqualTo(1);
        assertThat(qrService.resolverToken("  " + TOKEN.toUpperCase() + " ")).isEqualTo(1);
    }

    @Test
    void impideResolverUnQrRevocado() {
        EmprendimientoQr qr = qr(emprendimiento("PUBLICADO"));
        qr.setEstadoQr(EstadoQr.REVOCADO);
        when(qrRepository.findByTokenPublico(TOKEN)).thenReturn(Optional.of(qr));

        assertQrNoDisponible(() -> qrService.resolverToken(TOKEN));
    }

    @Test
    void impideResolverElQrDeUnEmprendimientoQueDejoDeEstarPublicado() {
        when(qrRepository.findByTokenPublico(TOKEN)).thenReturn(Optional.of(qr(emprendimiento("EN_REVISION"))));

        assertQrNoDisponible(() -> qrService.resolverToken(TOKEN));
    }

    @Test
    void unTokenConFormatoValidoQueNoExisteDa404() {
        when(qrRepository.findByTokenPublico(TOKEN)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> qrService.resolverToken(TOKEN)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    /** Valores límite del formato: 35 y 37 caracteres, un carácter no hexadecimal, sin guiones, vacío */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"3f0c2a8e-5b1d-4c7e-9a2f-6d8e1b4c7a9", "3f0c2a8e-5b1d-4c7e-9a2f-6d8e1b4c7a900",
            "3f0c2a8e-5b1d-4c7e-9a2f-6d8e1b4c7a9g", "3f0c2a8e5b1d4c7e9a2f6d8e1b4c7a90ab", "token-estable",
            "1' OR '1'='1"})
    void unTokenQueNoEsUuidDa404SinConsultarLaBase(String token) {
        assertThatThrownBy(() -> qrService.resolverToken(token)).isInstanceOf(RecursoNoEncontradoException.class);
        verify(qrRepository, never()).findByTokenPublico(any());
    }

    // ------------------------------------------------------------------ regenerar

    @Test
    void soloElPropietarioPuedeRegenerarElQr() {
        when(emprendimientosRepository.findById(1)).thenReturn(Optional.of(emprendimiento("PUBLICADO")));

        assertThatThrownBy(() -> qrService.regenerar(1, sesion(99, "EMPRENDEDOR")))
                .isInstanceOf(AccesoDenegadoException.class);
        verify(qrRepository, never()).save(any());
    }

    @Test
    void regenerarInvalidaElTokenAnterior() {
        Emprendimientos emprendimiento = emprendimiento("PUBLICADO");
        EmprendimientoQr qr = qr(emprendimiento);
        when(emprendimientosRepository.findById(1)).thenReturn(Optional.of(emprendimiento));
        when(qrRepository.findByEmprendimientoId(1)).thenReturn(Optional.of(qr));
        when(qrRepository.findByTokenPublico(TOKEN)).thenReturn(Optional.empty());
        when(qrRepository.save(qr)).thenReturn(qr);

        String nuevoToken = qrService.regenerar(1, sesion(7, "EMPRENDEDOR"));

        assertThat(nuevoToken).isNotEqualTo(TOKEN).hasSize(36).isEqualTo(qr.getTokenPublico());
        assertThatThrownBy(() -> qrService.resolverToken(TOKEN)).isInstanceOf(RecursoNoEncontradoException.class);
        verify(qrRepository).save(qr);
    }

    @Test
    void regenerarReactivaUnQrSuspendidoYUnAdministradorPuedeHacerlo() {
        Emprendimientos emprendimiento = emprendimiento("PUBLICADO");
        EmprendimientoQr qr = qr(emprendimiento);
        qr.setEstadoQr(EstadoQr.SUSPENDIDO);
        when(emprendimientosRepository.findById(1)).thenReturn(Optional.of(emprendimiento));
        when(qrRepository.findByEmprendimientoId(1)).thenReturn(Optional.of(qr));
        when(qrRepository.save(qr)).thenReturn(qr);

        qrService.regenerar(1, sesion(2, "ADMINISTRADOR"));

        assertThat(qr.getEstadoQr()).isEqualTo(EstadoQr.ACTIVO);
        assertThat(qr.getFechaRevocacion()).isNull();
    }

    @Test
    void noSeRegeneraElQrDeUnEmprendimientoNoPublicado() {
        when(emprendimientosRepository.findById(1)).thenReturn(Optional.of(emprendimiento("RECHAZADO")));

        assertQrNoDisponible(() -> qrService.regenerar(1, sesion(7, "EMPRENDEDOR")));
        verify(qrRepository, never()).save(any());
    }

    // ------------------------------------------------------------------ crear al aprobar

    @Test
    void crearSiNoExisteUsaLaInsercionSinConflicto() {
        when(qrRepository.insertarSiNoExiste(eq(1), anyString())).thenReturn(0);

        qrService.crearSiNoExiste(emprendimiento("PUBLICADO"), 2);

        verify(qrRepository).insertarSiNoExiste(eq(1), org.mockito.ArgumentMatchers.matches(
                "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$"));
        verify(qrRepository, never()).save(any());
    }

    // ------------------------------------------------------------------ utilidades

    private static void assertQrNoDisponible(org.assertj.core.api.ThrowableAssert.ThrowingCallable llamada) {
        assertThatThrownBy(llamada)
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.GONE);
                    assertThat(e.getCodigo()).isEqualTo(CodigoError.QR_NO_DISPONIBLE);
                });
    }

    private static CustomUserDetails sesion(int id, String rol) {
        Usuarios usuario = new Usuarios();
        usuario.setId(id);
        return new CustomUserDetails(usuario, List.of(new SimpleGrantedAuthority("ROLE_" + rol)));
    }

    private static Emprendimientos emprendimiento(String estado) {
        Usuarios propietario = new Usuarios();
        propietario.setId(7);
        Emprendimientos emprendimiento = new Emprendimientos();
        emprendimiento.setId(1);
        emprendimiento.setUsuarios(propietario);
        emprendimiento.setEstadoEmprendimiento(estado);
        return emprendimiento;
    }

    private static EmprendimientoQr qr(Emprendimientos emprendimiento) {
        EmprendimientoQr qr = new EmprendimientoQr();
        qr.setEmprendimiento(emprendimiento);
        qr.setTokenPublico(TOKEN);
        return qr;
    }
}
