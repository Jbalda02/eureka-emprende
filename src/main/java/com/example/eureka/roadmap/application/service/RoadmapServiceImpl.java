package com.example.eureka.roadmap.application.service;

import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.domain.model.DescripcionEmprendimiento;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosDescripcionRepository;
import com.example.eureka.roadmap.domain.model.Roadmap;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.roadmap.domain.service.RoadmapDescripcionBuilder;
import com.example.eureka.roadmap.infrastructure.dto.RoadmapDTO;
import com.example.eureka.roadmap.port.out.IRoadmapRepository;
import com.example.eureka.roadmap.port.in.RoadmapService;
import com.example.eureka.shared.config.openapi.GPTRoadmap;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Roadmap del emprendimiento generado con IA. Solo el dueño del emprendimiento o un ADMINISTRADOR pueden
 * verlo o generarlo (RNF-03), y la generación exige el consentimiento del dueño (RF-38, lo controla
 * {@link GPTRoadmap}).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoadmapServiceImpl implements RoadmapService {

    private final IRoadmapRepository roadmapRepository;
    private final GPTRoadmap gptRoadmap;
    private final IEmprendimientosRepository  emprendimientosRepository;
    private final IEmprendimientosDescripcionRepository emprendimientosDescripcionRepository;
    private final SecurityUtils securityUtils;
    private final RoadmapDescripcionBuilder descripcionBuilder = new RoadmapDescripcionBuilder();

    @Override
    public Roadmap findByIdCompany(Integer id) {
        Emprendimientos emp = emprendimientoAccesible(id);
        Roadmap roadmap = roadmapRepository.findByEmprendimiento(emp);
        if (roadmap == null) {
            throw new RecursoNoEncontradoException("El emprendimiento aún no tiene roadmap");
        }
        return roadmap;
    }

    @Override
    public Roadmap findById(Integer id) {
        return roadmapRepository.findById(id).orElse(null);
    }

    @Override
    public Roadmap save(RoadmapDTO roadmap) {
        if (roadmap == null || roadmap.getIdEmprendimiento() == null) {
            throw new BusinessException("El emprendimiento es obligatorio");
        }
        Emprendimientos emp = emprendimientoAccesible(roadmap.getIdEmprendimiento());
        Integer idTitular = emp.getUsuarios() == null ? null : emp.getUsuarios().getId();

        List<DescripcionEmprendimiento> descripcionEmprendimientos =
                emprendimientosDescripcionRepository
                        .findByEmprendimientoId(roadmap.getIdEmprendimiento());

        String historia = descripcionBuilder.construirHistoria(descripcionEmprendimientos);
        String objetivo = descripcionBuilder.construirObjetivo(descripcionEmprendimientos);

        roadmap.setHistoria(historia);
        roadmap.setObjetivo(objetivo);

        Roadmap rm;

        if (!roadmapRepository.existsByEmprendimiento(emp)) {
            // Crear roadmap nuevo (envía datos a la IA: exige el consentimiento del dueño)
            String contenido = gptRoadmap.generarRoadmap(idTitular, historia, objetivo);

            rm = new Roadmap();
            rm.setEmprendimiento(emp);
            rm.setHistoria(historia);
            rm.setObjetivo(objetivo);
            rm.setContenido(contenido);
            rm.setFechaCreacion(LocalDateTime.now());
        } else {
            rm = roadmapRepository.findByEmprendimiento(emp);

            boolean cambioHistoria = historia != null
                    ? !historia.equals(rm.getHistoria())
                    : rm.getHistoria() != null;

            boolean cambioObjetivo = objetivo != null
                    ? !objetivo.equals(rm.getObjetivo())
                    : rm.getObjetivo() != null;

            if (cambioHistoria || cambioObjetivo) {
                // Regenerar también envía datos a la IA. Si no cambió nada, no se envía nada
                String contenido = gptRoadmap.generarRoadmap(idTitular, historia, objetivo);
                rm.setHistoria(historia);
                rm.setObjetivo(objetivo);
                rm.setContenido(contenido);
            }
        }

        return roadmapRepository.save(rm);
    }

    @Override
    public Page<Roadmap> findAll(Pageable pageable) {
        return roadmapRepository.findAll(pageable);
    }

    /** El emprendimiento existe y pertenece al usuario autenticado, o este es ADMINISTRADOR */
    private Emprendimientos emprendimientoAccesible(Integer idEmprendimiento) {
        Emprendimientos emp = emprendimientosRepository.findById(idEmprendimiento)
                .orElseThrow(() -> new RecursoNoEncontradoException("Emprendimiento no encontrado"));
        if (securityUtils.esAdministrador()) {
            return emp;
        }
        Integer idDueno = emp.getUsuarios() == null ? null : emp.getUsuarios().getId();
        if (idDueno == null || !Objects.equals(idDueno, securityUtils.getIdUsuarioAutenticado())) {
            throw new AccesoDenegadoException("No tienes permiso para acceder al roadmap de este emprendimiento");
        }
        return emp;
    }
}
