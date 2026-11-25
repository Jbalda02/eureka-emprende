package com.example.eureka.entrepreneurship.aplication.service;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.entrepreneurship.domain.model.EmprendimientoQr;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientoQrRepository;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmprendimientoQrServiceTest {

    @Mock
    private IEmprendimientoQrRepository qrRepository;

    @Mock
    private IEmprendimientosRepository emprendimientosRepository;

    private EmprendimientoQrService qrService;

    @BeforeEach
    void setUp() {
        qrService = new EmprendimientoQrService(qrRepository, emprendimientosRepository);
    }

    @Test
    void conservaElTokenExistenteParaUnEmprendimientoPublicado() {
        Emprendimientos emprendimiento = emprendimientoPublicado();
        EmprendimientoQr qr = qrActivo(emprendimiento);
        when(emprendimientosRepository.findById(1)).thenReturn(Optional.of(emprendimiento));
        when(qrRepository.findByEmprendimientoId(1)).thenReturn(Optional.of(qr));

        assertEquals("token-estable", qrService.obtenerToken(1));
        assertEquals("token-estable", qrService.obtenerToken(1));
        verify(qrRepository, never()).save(any());
    }

    @Test
    void impideResolverUnQrRevocado() {
        EmprendimientoQr qr = qrActivo(emprendimientoPublicado());
        qr.setEstadoQr("REVOCADO");
        when(qrRepository.findByTokenPublico("token-estable")).thenReturn(Optional.of(qr));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> qrService.resolverToken("token-estable"));
        assertEquals(HttpStatus.GONE, error.getStatusCode());
    }

    @Test
    void soloElPropietarioPuedeRegenerarElQr() {
        Emprendimientos emprendimiento = emprendimientoPublicado();
        when(emprendimientosRepository.findById(1)).thenReturn(Optional.of(emprendimiento));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> qrService.regenerar(1, 99));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(qrRepository, never()).save(any());
    }

    @Test
    void regenerarInvalidaElTokenAnterior() {
        Emprendimientos emprendimiento = emprendimientoPublicado();
        EmprendimientoQr qr = qrActivo(emprendimiento);
        when(emprendimientosRepository.findById(1)).thenReturn(Optional.of(emprendimiento));
        when(qrRepository.findByEmprendimientoId(1)).thenReturn(Optional.of(qr));
        when(qrRepository.findByTokenPublico("token-estable")).thenReturn(Optional.empty());
        when(qrRepository.save(qr)).thenReturn(qr);

        String nuevoToken = qrService.regenerar(1, 7);

        assertNotEquals("token-estable", nuevoToken);
        assertEquals(nuevoToken, qr.getTokenPublico());
        ResponseStatusException anterior = assertThrows(ResponseStatusException.class,
                () -> qrService.resolverToken("token-estable"));
        assertEquals(HttpStatus.NOT_FOUND, anterior.getStatusCode());
        verify(qrRepository).save(qr);
    }

    private Emprendimientos emprendimientoPublicado() {
        Usuarios propietario = new Usuarios();
        propietario.setId(7);
        Emprendimientos emprendimiento = new Emprendimientos();
        emprendimiento.setId(1);
        emprendimiento.setUsuarios(propietario);
        emprendimiento.setEstadoEmprendimiento("PUBLICADO");
        return emprendimiento;
    }

    private EmprendimientoQr qrActivo(Emprendimientos emprendimiento) {
        EmprendimientoQr qr = new EmprendimientoQr();
        qr.setEmprendimiento(emprendimiento);
        qr.setTokenPublico("token-estable");
        return qr;
    }
}
