package com.example.eureka.entrepreneurship.port.in;

import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.solicitudes.domain.model.SolicitudAprobacion;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.entrepreneurship.infrastructure.dto.publico.EmprendimientoListaPublicoDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.publico.MiniEmprendimientoDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.request.EmprendimientoRequestDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.response.EmprendimientoDetallesDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.response.EmprendimientoListadoResponseDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.response.EmprendimientoPublicoDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.shared.EmprendimientoDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.shared.EmprendimientoPorCategoriaDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.shared.EmprendimientoResponseDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.shared.VistaEmprendedorDTO;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface EmprendimientoService {

    Integer estructuraEmprendimiento(EmprendimientoRequestDTO emprendimientoRequestDTO) throws Exception;

    List<MiniEmprendimientoDTO> obtenerEmprendimientos();

    SolicitudAprobacion guardarPropuestaEmprendimiento(Integer emprendimientoId,
                                                       EmprendimientoDetallesDTO dto,
                                                       Usuarios usuario);


    List<EmprendimientoListaPublicoDTO> obtenesListaDeEmprendimientos(Usuarios usuario);

    EmprendimientoPorCategoriaDTO obtenerEmprendimientosPorCategoria(Integer categoriaId);

    EmprendimientoResponseDTO obtenerEmprendimientoPorId(Integer id);

    Emprendimientos crearBorradorEmprendimiento(@Valid EmprendimientoDTO emprendimientoDTO, Usuarios usuario);

    EmprendimientoResponseDTO obtenerEmprendimientoCompletoPorId(Integer id);

    /**
     * Ficha pública: solo de emprendimientos PUBLICADOS (404 si no), salvo para su dueño o un
     * ADMINISTRADOR. {@code idSolicitante} es null para un visitante sin sesión
     */
    EmprendimientoPublicoDTO obtenerEmprendimientoPublicoPorId(Integer id, Integer idSolicitante, boolean esAdministrador);


    EmprendimientoResponseDTO actualizarEmprendimiento(Integer id, EmprendimientoRequestDTO emprendimientoRequestDTO) throws Exception;

    // Nuevos métodos para sistema de aprobación
    SolicitudAprobacion enviarParaAprobacion(Integer emprendimientoId, Usuarios usuario);
    VistaEmprendedorDTO obtenerVistaEmprendedor(Integer emprendimientoId);

    Page<EmprendimientoListadoResponseDTO> obtenerEmprendimientosPorUsuario(Usuarios usuario, Pageable pageable);


    /**
     * Obtener emprendimientos filtrados por nombre, tipo, categoría y ciudad, paginado
     */
    Page<EmprendimientoListadoResponseDTO> obtenerEmprendimientosFiltrado(String nombre, String tipo, String subtipo, String categoria, String ciudad, Pageable pageable);

    void inactivarEmprendimiento(Integer id) throws Exception;

    void activarEmprendimiento(Integer id) throws Exception;
}
