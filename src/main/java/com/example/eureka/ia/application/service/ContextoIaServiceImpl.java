package com.example.eureka.ia.application.service;

import com.example.eureka.autoevaluacion.infrastructure.dto.ResultadoAutoevaluacionDTO;
import com.example.eureka.autoevaluacion.port.in.AutoevaluacionService;
import com.example.eureka.entrepreneurship.domain.model.DescripcionEmprendimiento;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosDescripcionRepository;
import com.example.eureka.ia.domain.model.ContextoEmprendimientoIa;
import com.example.eureka.ia.domain.model.NegocioIa;
import com.example.eureka.ia.domain.model.ContextoUsuarioIa;
import com.example.eureka.ia.domain.model.IndicadoresIa;
import com.example.eureka.ia.domain.model.PerfilIa;
import com.example.eureka.ia.port.in.ContextoIaService;
import com.example.eureka.ia.port.out.IIndicadoresIaRepository;
import com.example.eureka.perfil.domain.ReglasPerfil;
import com.example.eureka.perfil.domain.model.PerfilEmprendedor;
import com.example.eureka.perfil.port.out.IPerfilEmprendedorRepository;
import com.example.eureka.roadmap.domain.service.RoadmapDescripcionBuilder;
import com.example.eureka.roadmap.domain.service.SeguimientoRoadmap;
import com.example.eureka.roadmap.port.out.IRoadmapVersionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Contexto de la IA a partir de datos persistidos (T5.3, T5.8, RNF-05). Solo copia campos consentidos a
 * registros que, por diseño, no tienen correos, nombres de personas ni secretos (RNF-17).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ContextoIaServiceImpl implements ContextoIaService {

    /** Brechas de la autoevaluación que se informan */
    static final int MAX_BRECHAS = 3;

    private final IIndicadoresIaRepository indicadores;
    private final IPerfilEmprendedorRepository perfiles;
    private final IEmprendimientosDescripcionRepository descripciones;
    private final AutoevaluacionService autoevaluacionService;
    private final IRoadmapVersionRepository versiones;
    private final Clock clock;
    private final RoadmapDescripcionBuilder descripcionBuilder = new RoadmapDescripcionBuilder();

    @Override
    @Transactional(readOnly = true)
    public ContextoEmprendimientoIa contextoDeEmprendimiento(Emprendimientos emprendimiento) {
        Integer idTitular = emprendimiento.getUsuarios() == null ? null : emprendimiento.getUsuarios().getId();
        return construir(emprendimiento, perfilDe(idTitular), idTitular);
    }

    @Override
    @Transactional(readOnly = true)
    public ContextoUsuarioIa contextoDeUsuario(Integer idUsuario, Integer idEmprendimientoFoco) {
        PerfilIa perfil = perfilDe(idUsuario);
        List<ContextoEmprendimientoIa> emprendimientos = indicadores.findByUsuarios_IdOrderByIdAsc(idUsuario).stream()
                // Defensa adicional de RF-19: nunca un emprendimiento de otro usuario
                .filter(e -> e.getUsuarios() != null && Objects.equals(e.getUsuarios().getId(), idUsuario))
                .filter(e -> idEmprendimientoFoco == null || idEmprendimientoFoco.equals(e.getId()))
                .map(e -> {
                    ContextoEmprendimientoIa contexto = construir(e, perfil, idUsuario);
                    return versiones.findFirstByIdEmprendimientoAndVigenteTrue(e.getId())
                            .map(v -> contexto.conAvance(SeguimientoRoadmap.paraIa(v, contexto)))
                            .orElse(contexto);
                })
                .toList();
        return new ContextoUsuarioIa(perfil, emprendimientos, idEmprendimientoFoco);
    }

    private ContextoEmprendimientoIa construir(Emprendimientos e, PerfilIa perfil, Integer idTitular) {
        Integer id = e.getId();
        List<DescripcionEmprendimiento> textos = descripciones.findByEmprendimientoId(id);
        Long vistas = indicadores.sumarVisualizaciones(id);
        Double promedio = indicadores.promedioEstrellas(id);
        long autoevaluaciones = indicadores.contarAutoevaluaciones(id);
        boolean foto = e.getUsuarios() != null && e.getUsuarios().getFotoPerfil() != null
                && !e.getUsuarios().getFotoPerfil().isBlank();
        IndicadoresIa datos = new IndicadoresIa(
                vistas == null ? 0 : vistas,
                indicadores.contarValoraciones(id),
                promedio == null ? null : BigDecimal.valueOf(promedio).setScale(2, RoundingMode.HALF_UP),
                autoevaluaciones,
                autoevaluaciones == 0 ? null : indicadores.fechaUltimaAutoevaluacion(id),
                indicadores.contarQrActivos(id) > 0,
                indicadores.contarImagenes(id),
                foto);

        String etapa = null;
        List<String> brechas = List.of();
        if (autoevaluaciones > 0) {
            ResultadoAutoevaluacionDTO resultado = ultimaAutoevaluacion(id, idTitular);
            if (resultado != null) {
                etapa = resultado.etapa() == null ? null : resultado.etapa().nombre();
                brechas = resultado.brechas() == null ? List.of() : resultado.brechas().stream()
                        .map(ResultadoAutoevaluacionDTO.Dimension::dimension)
                        .filter(Objects::nonNull)
                        .limit(MAX_BRECHAS)
                        .toList();
            }
        }
        return new ContextoEmprendimientoIa(id, e.getNombreComercial(), e.getEstadoEmprendimiento(),
                descripcionBuilder.construirHistoria(textos), descripcionBuilder.construirObjetivo(textos),
                perfil, datos, etapa, brechas, null, negocioDe(e, textos));
    }

    /** Datos del negocio en sí (RF-12): lo que ofrece, a quién, qué lo diferencia, tipo, categorías y ciudad */
    private NegocioIa negocioDe(Emprendimientos e, List<DescripcionEmprendimiento> textos) {
        String tipo = null;
        if (e.getTiposEmprendimientos() != null) {
            tipo = java.util.stream.Stream.of(e.getTiposEmprendimientos().getTipo(), e.getTiposEmprendimientos().getSubTipo())
                    .filter(t -> t != null && !t.isBlank())
                    .map(String::trim)
                    .collect(java.util.stream.Collectors.joining(" - "));
        }
        List<String> categorias = e.getEmprendimientoCategorias() == null ? List.of()
                : e.getEmprendimientoCategorias().stream()
                        .map(c -> c.getCategoria() == null ? null : c.getCategoria().getNombre())
                        .filter(n -> n != null && !n.isBlank())
                        .distinct()
                        .toList();
        String ciudad = e.getCiudades() == null ? null : e.getCiudades().getNombreCiudad();
        Integer anio = e.getAnioCreacion() == null ? null : e.getAnioCreacion().getYear();
        return new NegocioIa(tipo == null || tipo.isBlank() ? null : tipo, categorias, ciudad, anio,
                descripcionBuilder.construir(textos, RoadmapDescripcionBuilder.DESC_OFERTA),
                descripcionBuilder.construir(textos, RoadmapDescripcionBuilder.DESC_DIFERENCIADOR),
                descripcionBuilder.construir(textos, RoadmapDescripcionBuilder.DESC_PUBLICO_OBJETIVO));
    }

    /** El resultado (RF-08) de la autoevaluación más reciente; null si no se puede interpretar */
    private ResultadoAutoevaluacionDTO ultimaAutoevaluacion(Integer idEmprendimiento, Integer idTitular) {
        List<Integer> ids = indicadores.idsAutoevaluaciones(idEmprendimiento, PageRequest.of(0, 1));
        if (ids.isEmpty() || idTitular == null) {
            return null;
        }
        try {
            return autoevaluacionService.obtenerResultado(ids.get(0), idTitular, false);
        } catch (RuntimeException e) {
            log.warn("modulo=ia operacion=contexto resultado=sin_resultado_autoevaluacion emprendimientoId={} causa={}",
                    idEmprendimiento, e.getClass().getSimpleName());
            return null;
        }
    }

    private PerfilIa perfilDe(Integer idUsuario) {
        if (idUsuario == null) {
            return PerfilIa.VACIO;
        }
        return perfiles.findByUsuario_Id(idUsuario).map(this::aPerfilIa).orElse(PerfilIa.VACIO);
    }

    private PerfilIa aPerfilIa(PerfilEmprendedor p) {
        return new PerfilIa(
                p.getSector() == null ? null : p.getSector().getNombre(),
                p.getEtapa() == null ? null : p.getEtapa().getNombre(),
                p.getObjetivo() == null ? null : p.getObjetivo().getNombre(),
                ReglasPerfil.antiguedadMeses(p.getFechaInicioActividades(), LocalDate.now(clock)),
                p.getTamanoEquipo(),
                p.getCiudad() == null ? null : p.getCiudad().getNombreCiudad());
    }
}
