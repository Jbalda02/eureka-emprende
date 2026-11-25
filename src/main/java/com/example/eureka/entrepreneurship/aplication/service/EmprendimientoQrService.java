package com.example.eureka.entrepreneurship.aplication.service;

import com.example.eureka.entrepreneurship.domain.model.EmprendimientoQr;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientoQrRepository;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class EmprendimientoQrService {

    private final IEmprendimientoQrRepository qrRepository;
    private final IEmprendimientosRepository emprendimientosRepository;

    public EmprendimientoQrService(IEmprendimientoQrRepository qrRepository,
                                   IEmprendimientosRepository emprendimientosRepository) {
        this.qrRepository = qrRepository;
        this.emprendimientosRepository = emprendimientosRepository;
    }

    @Transactional(readOnly = true)
    public String obtenerToken(Integer emprendimientoId) {
        requirePublished(emprendimientoId);
        EmprendimientoQr qr = qrRepository.findByEmprendimientoId(emprendimientoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "QR no disponible"));
        if (!"ACTIVO".equals(qr.getEstadoQr())) {
            throw new ResponseStatusException(HttpStatus.GONE, "QR no disponible");
        }
        return qr.getTokenPublico();
    }

    @Transactional(readOnly = true)
    public Integer resolverToken(String tokenPublico) {
        EmprendimientoQr qr = qrRepository.findByTokenPublico(tokenPublico)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "QR no encontrado"));
        if (!"ACTIVO".equals(qr.getEstadoQr())
                || !"PUBLICADO".equals(qr.getEmprendimiento().getEstadoEmprendimiento())) {
            throw new ResponseStatusException(HttpStatus.GONE, "QR no disponible");
        }
        return qr.getEmprendimiento().getId();
    }

    @Transactional
    public void crearSiNoExiste(Emprendimientos emprendimiento) {
        if (qrRepository.findByEmprendimientoId(emprendimiento.getId()).isPresent()) {
            return;
        }
        EmprendimientoQr qr = new EmprendimientoQr();
        qr.setEmprendimiento(emprendimiento);
        qr.setTokenPublico(UUID.randomUUID().toString());
        qrRepository.save(qr);
    }

    @Transactional
    public String regenerar(Integer emprendimientoId, Integer usuarioId) {
        Emprendimientos emprendimiento = requirePublished(emprendimientoId);
        if (!emprendimiento.getUsuarios().getId().equals(usuarioId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes acceso a este emprendimiento");
        }
        EmprendimientoQr qr = qrRepository.findByEmprendimientoId(emprendimientoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "QR no disponible"));
        qr.setTokenPublico(UUID.randomUUID().toString());
        qr.setEstadoQr("ACTIVO");
        qr.setFechaRevocacion(null);
        return qrRepository.save(qr).getTokenPublico();
    }

    private Emprendimientos requirePublished(Integer emprendimientoId) {
        Emprendimientos emprendimiento = emprendimientosRepository.findById(emprendimientoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Emprendimiento no encontrado"));
        if (!"PUBLICADO".equals(emprendimiento.getEstadoEmprendimiento())) {
            throw new ResponseStatusException(HttpStatus.GONE, "Emprendimiento no publicado");
        }
        return emprendimiento;
    }
}
