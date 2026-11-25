package com.example.eureka.perfil.application.service;

import com.example.eureka.perfil.domain.model.CatalogoPerfil;
import com.example.eureka.perfil.domain.model.EtapaEmprendimiento;
import com.example.eureka.perfil.domain.model.ObjetivoEmprendimiento;
import com.example.eureka.perfil.domain.model.SectorEmprendimiento;
import com.example.eureka.perfil.domain.model.TipoCatalogo;
import com.example.eureka.perfil.infrastructure.dto.request.CatalogoRequestDTO;
import com.example.eureka.perfil.infrastructure.dto.response.CatalogosPerfilDTO;
import com.example.eureka.perfil.infrastructure.dto.response.ElementoCatalogoDTO;
import com.example.eureka.perfil.port.in.CatalogoPerfilService;
import com.example.eureka.perfil.port.out.CatalogoPerfilRepository;
import com.example.eureka.perfil.port.out.IEtapaEmprendimientoRepository;
import com.example.eureka.perfil.port.out.IObjetivoEmprendimientoRepository;
import com.example.eureka.perfil.port.out.IPerfilEmprendedorRepository;
import com.example.eureka.perfil.port.out.ISectorEmprendimientoRepository;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CatalogoPerfilServiceImpl implements CatalogoPerfilService {

    private final ISectorEmprendimientoRepository sectores;
    private final IEtapaEmprendimientoRepository etapas;
    private final IObjetivoEmprendimientoRepository objetivos;
    private final IPerfilEmprendedorRepository perfiles;

    @Override
    @Transactional(readOnly = true)
    public List<ElementoCatalogoDTO> listar(TipoCatalogo tipo, boolean incluirInactivos) {
        CatalogoPerfilRepository<CatalogoPerfil> repositorio = repositorio(tipo);
        List<CatalogoPerfil> elementos = incluirInactivos
                ? repositorio.findAllByOrderByOrdenAscNombreAsc()
                : repositorio.findAllByActivoTrueOrderByOrdenAscNombreAsc();
        return elementos.stream().map(ElementoCatalogoDTO::de).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogosPerfilDTO listarParaFormulario() {
        return new CatalogosPerfilDTO(listar(TipoCatalogo.SECTORES, false), listar(TipoCatalogo.ETAPAS, false),
                listar(TipoCatalogo.OBJETIVOS, false));
    }

    @Override
    @Transactional(readOnly = true)
    public ElementoCatalogoDTO obtener(TipoCatalogo tipo, Integer id) {
        return ElementoCatalogoDTO.de(buscar(tipo, id));
    }

    @Override
    @Transactional
    public ElementoCatalogoDTO crear(TipoCatalogo tipo, CatalogoRequestDTO datos) {
        String nombre = datos.getNombre().trim();
        CatalogoPerfilRepository<CatalogoPerfil> repositorio = repositorio(tipo);
        if (repositorio.existsByNombreIgnoreCase(nombre)) {
            throw conflicto(tipo.nombreRepetido(nombre));
        }
        CatalogoPerfil elemento = nuevo(tipo);
        aplicar(elemento, datos, nombre);
        CatalogoPerfil guardado = guardar(tipo, repositorio, elemento, nombre);
        log.info("modulo=catalogos operacion=crear resultado=exito catalogo={} id={}", tipo.getRuta(), guardado.getId());
        return ElementoCatalogoDTO.de(guardado);
    }

    @Override
    @Transactional
    public ElementoCatalogoDTO actualizar(TipoCatalogo tipo, Integer id, CatalogoRequestDTO datos) {
        CatalogoPerfil elemento = buscar(tipo, id);
        String nombre = datos.getNombre().trim();
        CatalogoPerfilRepository<CatalogoPerfil> repositorio = repositorio(tipo);
        if (repositorio.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
            throw conflicto(tipo.nombreRepetido(nombre));
        }
        aplicar(elemento, datos, nombre);
        CatalogoPerfil guardado = guardar(tipo, repositorio, elemento, nombre);
        log.info("modulo=catalogos operacion=actualizar resultado=exito catalogo={} id={}", tipo.getRuta(), id);
        return ElementoCatalogoDTO.de(guardado);
    }

    @Override
    @Transactional
    public void eliminar(TipoCatalogo tipo, Integer id) {
        CatalogoPerfil elemento = buscar(tipo, id);
        long usos = usos(tipo, id);
        if (usos > 0) {
            throw conflicto(tipo.enUso(elemento.getNombre(), usos));
        }
        repositorio(tipo).delete(elemento);
        log.info("modulo=catalogos operacion=eliminar resultado=exito catalogo={} id={}", tipo.getRuta(), id);
    }

    // ---------------------------------------------------------------- utilidades

    private CatalogoPerfil buscar(TipoCatalogo tipo, Integer id) {
        return repositorio(tipo).findById(id).orElseThrow(() -> new RecursoNoEncontradoException(tipo.noExiste(id)));
    }

    private static void aplicar(CatalogoPerfil elemento, CatalogoRequestDTO datos, String nombre) {
        elemento.setNombre(nombre);
        String descripcion = datos.getDescripcion() == null ? null : datos.getDescripcion().trim();
        elemento.setDescripcion(descripcion == null || descripcion.isEmpty() ? null : descripcion);
        elemento.setOrden(datos.getOrden() == null ? 0 : datos.getOrden());
        elemento.setActivo(datos.getActivo() == null || datos.getActivo());
    }

    /** saveAndFlush: si otro administrador creó el mismo nombre a la vez, el índice único da 409, no 500 */
    private static CatalogoPerfil guardar(TipoCatalogo tipo, CatalogoPerfilRepository<CatalogoPerfil> repositorio,
                                          CatalogoPerfil elemento, String nombre) {
        try {
            return repositorio.saveAndFlush(elemento);
        } catch (DataIntegrityViolationException e) {
            throw conflicto(tipo.nombreRepetido(nombre));
        }
    }

    private static BusinessException conflicto(String mensaje) {
        return new BusinessException(HttpStatus.CONFLICT, CodigoError.CONFLICTO, mensaje);
    }

    @SuppressWarnings("unchecked")
    private CatalogoPerfilRepository<CatalogoPerfil> repositorio(TipoCatalogo tipo) {
        CatalogoPerfilRepository<?> repositorio = switch (tipo) {
            case SECTORES -> sectores;
            case ETAPAS -> etapas;
            case OBJETIVOS -> objetivos;
        };
        return (CatalogoPerfilRepository<CatalogoPerfil>) repositorio;
    }

    private static CatalogoPerfil nuevo(TipoCatalogo tipo) {
        return switch (tipo) {
            case SECTORES -> new SectorEmprendimiento();
            case ETAPAS -> new EtapaEmprendimiento();
            case OBJETIVOS -> new ObjetivoEmprendimiento();
        };
    }

    private long usos(TipoCatalogo tipo, Integer id) {
        return switch (tipo) {
            case SECTORES -> perfiles.countBySector_Id(id);
            case ETAPAS -> perfiles.countByEtapa_Id(id);
            case OBJETIVOS -> perfiles.countByObjetivo_Id(id);
        };
    }
}
