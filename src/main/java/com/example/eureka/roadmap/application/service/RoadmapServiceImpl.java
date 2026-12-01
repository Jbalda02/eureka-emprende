package com.example.eureka.roadmap.application.service;

import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.ia.domain.model.ContextoEmprendimientoIa;
import com.example.eureka.ia.domain.model.PlanRoadmapIa;
import com.example.eureka.ia.domain.model.ResultadoIa;
import com.example.eureka.ia.domain.model.SolicitudRoadmapIa;
import com.example.eureka.ia.port.in.ContextoIaService;
import com.example.eureka.ia.port.in.ServicioIa;
import com.example.eureka.ia.port.out.IIndicadoresIaRepository;
import com.example.eureka.roadmap.domain.model.CompletadaPor;
import com.example.eureka.roadmap.domain.model.EstadoTarea;
import com.example.eureka.roadmap.domain.model.HitoRoadmap;
import com.example.eureka.roadmap.domain.model.Retroalimentacion;
import com.example.eureka.roadmap.domain.model.Roadmap;
import com.example.eureka.roadmap.domain.model.RoadmapTarea;
import com.example.eureka.roadmap.domain.model.RoadmapVersion;
import com.example.eureka.roadmap.domain.model.TipoVerificacion;
import com.example.eureka.roadmap.domain.service.ConstructorRoadmap;
import com.example.eureka.roadmap.domain.service.SeguimientoRoadmap;
import com.example.eureka.roadmap.infrastructure.dto.response.HitoDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.MisRoadmapsDTO;
import com.example.eureka.roadmap.infrastructure.dto.response.RoadmapDetalleDTO;
import com.example.eureka.roadmap.infrastructure.mapper.RoadmapMapper;
import com.example.eureka.roadmap.port.in.RoadmapService;
import com.example.eureka.roadmap.port.out.IRoadmapRepository;
import com.example.eureka.roadmap.port.out.IRoadmapTareaRepository;
import com.example.eureka.roadmap.port.out.IRoadmapVersionRepository;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.logging.RegistroOperacion;
import com.example.eureka.shared.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Roadmap adaptativo (T5.3 a T5.5; RF-12 a RF-17). La generación pasa siempre por {@link ServicioIa}
 * (consentimiento, tiempo límite y plantilla de respaldo) y nunca ocurre sin que el usuario la pida
 * (RF-14): consultar el roadmap solo reevalúa los hitos.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoadmapServiceImpl implements RoadmapService {

    private static final String MODULO = "roadmap";

    private final IRoadmapRepository roadmapRepository;
    private final IRoadmapVersionRepository versiones;
    private final IRoadmapTareaRepository tareas;
    private final IEmprendimientosRepository emprendimientosRepository;
    private final IIndicadoresIaRepository indicadoresRepository;
    private final ContextoIaService contextoIaService;
    private final ServicioIa servicioIa;
    private final RoadmapPersistencia persistencia;
    private final RoadmapMapper mapper;
    private final SecurityUtils securityUtils;
    private final Clock clock;

    @Override
    @Transactional
    public RoadmapDetalleDTO obtener(Integer idEmprendimiento) {
        Emprendimientos emp = emprendimientoAccesible(idEmprendimiento);
        Optional<RoadmapVersion> vigente = versiones.findFirstByIdEmprendimientoAndVigenteTrue(emp.getId());
        if (vigente.isPresent()) {
            RoadmapVersion version = vigente.get();
            actualizarHitos(version, contextoIaService.contextoDeEmprendimiento(emp));
            return mapper.aDetalle(version, emp.getNombreComercial());
        }
        return heredado(emp)
                .map(r -> mapper.desdeHeredado(r, emp.getId(), emp.getNombreComercial()))
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, CodigoError.ROADMAP_NO_GENERADO,
                        "El emprendimiento aún no tiene roadmap"));
    }

    @Override
    public RoadmapDetalleDTO generar(Integer idEmprendimiento) {
        Emprendimientos emp = emprendimientoAccesible(idEmprendimiento);
        if (versiones.findFirstByIdEmprendimientoAndVigenteTrue(emp.getId()).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, CodigoError.CONFLICTO,
                    "El emprendimiento ya tiene un roadmap. Usa la opción de regenerar para crear uno nuevo.");
        }
        return crearVersion(emp, "generar");
    }

    @Override
    public RoadmapDetalleDTO regenerar(Integer idEmprendimiento) {
        return crearVersion(emprendimientoAccesible(idEmprendimiento), "regenerar");
    }

    @Override
    public RoadmapDetalleDTO obtenerOGenerar(Integer idEmprendimiento) {
        Emprendimientos emp = emprendimientoAccesible(idEmprendimiento);
        if (versiones.findFirstByIdEmprendimientoAndVigenteTrue(emp.getId()).isPresent() || heredado(emp).isPresent()) {
            return obtener(idEmprendimiento);
        }
        return crearVersion(emp, "generar");
    }

    @Override
    @Transactional
    public MisRoadmapsDTO misRoadmaps() {
        Integer idUsuario = usuarioAutenticado();
        List<MisRoadmapsDTO.EmprendimientoDTO> lista = new ArrayList<>();
        List<RoadmapTarea> todas = new ArrayList<>();
        for (Emprendimientos emp : indicadoresRepository.findByUsuarios_IdOrderByIdAsc(idUsuario)) {
            if (emp.getUsuarios() == null || !Objects.equals(emp.getUsuarios().getId(), idUsuario)) {
                continue;
            }
            MisRoadmapsDTO.ResumenDTO resumen = null;
            Optional<RoadmapVersion> vigente = versiones.findFirstByIdEmprendimientoAndVigenteTrue(emp.getId());
            if (vigente.isPresent()) {
                actualizarHitos(vigente.get(), contextoIaService.contextoDeEmprendimiento(emp));
                resumen = mapper.aResumen(vigente.get());
                todas.addAll(vigente.get().tareas());
            } else {
                resumen = heredado(emp).map(r -> mapper.resumenHeredado(r, emp.getId())).orElse(null);
            }
            lista.add(new MisRoadmapsDTO.EmprendimientoDTO(emp.getId(), emp.getNombreComercial(),
                    emp.getEstadoEmprendimiento(), resumen));
        }
        return new MisRoadmapsDTO(RoadmapMapper.avance(SeguimientoRoadmap.avance(todas)), lista);
    }

    @Override
    @Transactional
    public RoadmapDetalleDTO.TareaActualizadaDTO cambiarEstadoTarea(Long idTarea, EstadoTarea estado) {
        Integer idUsuario = usuarioAutenticado();
        RoadmapTarea tarea = tareaPropia(idTarea, idUsuario, "marcar_tarea");
        if (tarea.getTipoVerificacion() == TipoVerificacion.HITO) {
            throw new BusinessException(HttpStatus.CONFLICT, CodigoError.TAREA_AUTOMATICA,
                    "Esta tarea se completa sola cuando se cumple su hito: " + tarea.getHito().getDescripcion() + ".");
        }
        if (estado == EstadoTarea.COMPLETADA && !tarea.completada()) {
            tarea.completar(CompletadaPor.EMPRENDEDOR, Instant.now(clock));
        } else if (estado == EstadoTarea.PENDIENTE && tarea.completada()) {
            tarea.reabrir();
        }
        RoadmapTarea guardada = tareas.save(tarea);
        RegistroOperacion.info(log, MODULO, "marcar_tarea", estado.name().toLowerCase(), idUsuario, "tareaId=" + idTarea);
        return mapper.aTareaActualizada(guardada);
    }

    @Override
    @Transactional
    public RoadmapDetalleDTO.TareaActualizadaDTO registrarRetroalimentacion(Long idTarea, Retroalimentacion valor) {
        Integer idUsuario = usuarioAutenticado();
        RoadmapTarea tarea = tareaPropia(idTarea, idUsuario, "retroalimentacion");
        tarea.setRetroalimentacion(valor);
        tarea.setFechaRetroalimentacion(valor == null ? null : Instant.now(clock));
        RoadmapTarea guardada = tareas.save(tarea);
        RegistroOperacion.info(log, MODULO, "retroalimentacion", valor == null ? "quitada" : valor.name().toLowerCase(),
                idUsuario, "tareaId=" + idTarea);
        return mapper.aTareaActualizada(guardada);
    }

    @Override
    public List<HitoDTO> hitos() {
        return Arrays.stream(HitoRoadmap.values()).map(h -> new HitoDTO(h.name(), h.getDescripcion())).toList();
    }

    @Override
    public Page<Roadmap> findAll(Pageable pageable) {
        return roadmapRepository.findAll(pageable);
    }

    // ---------------------------------------------------------------- generación

    private RoadmapDetalleDTO crearVersion(Emprendimientos emp, String operacion) {
        Integer idTitular = emp.getUsuarios() == null ? null : emp.getUsuarios().getId();
        Integer idSolicitante = securityUtils.getIdUsuarioAutenticado();
        ContextoEmprendimientoIa contexto = contextoIaService.contextoDeEmprendimiento(emp);
        // Exige el consentimiento del DUEÑO (403 sin contactar al proveedor) y nunca falla por el proveedor
        ResultadoIa<PlanRoadmapIa> resultado = servicioIa.generarRoadmap(idTitular,
                new SolicitudRoadmapIa(contexto, HitoRoadmap.paraIa()));
        Instant ahora = Instant.now(clock);
        RoadmapVersion version = ConstructorRoadmap.construir(resultado, emp.getId(),
                versiones.ultimoNumeroVersion(emp.getId()) + 1, idSolicitante, ahora);
        SeguimientoRoadmap.aplicarHitos(version, contexto, ahora);
        RoadmapVersion guardada = persistencia.guardarNueva(version);
        RegistroOperacion.info(log, MODULO, operacion, "ok", idSolicitante,
                "emprendimientoId=" + emp.getId() + " version=" + guardada.getNumeroVersion() + " origen="
                        + guardada.getOrigen() + " degradado=" + guardada.isDegradado());
        return mapper.aDetalle(guardada, emp.getNombreComercial());
    }

    private void actualizarHitos(RoadmapVersion version, ContextoEmprendimientoIa contexto) {
        List<RoadmapTarea> cerradas = SeguimientoRoadmap.aplicarHitos(version, contexto, Instant.now(clock));
        if (!cerradas.isEmpty()) {
            tareas.saveAll(cerradas);
            RegistroOperacion.info(log, MODULO, "cerrar_tareas_por_hito", "ok", null,
                    "emprendimientoId=" + version.getIdEmprendimiento() + " tareas=" + cerradas.size());
        }
    }

    // ---------------------------------------------------------------- permisos (RNF-03)

    /** El emprendimiento existe y es del usuario autenticado, o este es ADMINISTRADOR */
    private Emprendimientos emprendimientoAccesible(Integer idEmprendimiento) {
        if (idEmprendimiento == null) {
            throw new BusinessException("El emprendimiento es obligatorio");
        }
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

    /** La tarea existe, es de un emprendimiento del usuario y de la versión vigente */
    private RoadmapTarea tareaPropia(Long idTarea, Integer idUsuario, String operacion) {
        RoadmapTarea tarea = tareas.findById(idTarea)
                .orElseThrow(() -> new RecursoNoEncontradoException("Tarea no encontrada"));
        RoadmapVersion version = tarea.getFase().getVersion();
        Integer idDueno = emprendimientosRepository.findById(version.getIdEmprendimiento())
                .map(e -> e.getUsuarios() == null ? null : e.getUsuarios().getId())
                .orElse(null);
        if (idDueno == null || !Objects.equals(idDueno, idUsuario)) {
            RegistroOperacion.warn(log, MODULO, operacion, "denegado", idUsuario, "tareaId=" + idTarea);
            throw new AccesoDenegadoException("No tienes permiso para modificar esta tarea");
        }
        if (!version.isVigente()) {
            throw new BusinessException(HttpStatus.CONFLICT, CodigoError.CONFLICTO,
                    "La tarea es de una versión anterior del roadmap. Consulta el roadmap vigente.");
        }
        return tarea;
    }

    private Integer usuarioAutenticado() {
        Integer id = securityUtils.getIdUsuarioAutenticado();
        if (id == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
        return id;
    }

    private Optional<Roadmap> heredado(Emprendimientos emp) {
        return roadmapRepository.findByEmprendimientoOrderByFechaCreacionDescIdDesc(emp).stream().findFirst();
    }
}
