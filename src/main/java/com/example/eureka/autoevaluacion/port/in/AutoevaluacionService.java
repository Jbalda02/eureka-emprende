package com.example.eureka.autoevaluacion.port.in;

import com.example.eureka.autoevaluacion.infrastructure.dto.ListadoAutoevaluacionDTO;
import com.example.eureka.autoevaluacion.infrastructure.dto.RespuestaResponseDTO;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.autoevaluacion.domain.model.Respuesta;
import com.example.eureka.formulario.infrastructure.dto.response.OpcionRespuestaDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface AutoevaluacionService {

    Respuesta findById(Long idRespuesta);

    Page<ListadoAutoevaluacionDTO> listarAutoevaluaciones(Pageable pageable);

    /** Solo las autoevaluaciones de los emprendimientos del usuario */
    Page<ListadoAutoevaluacionDTO> listarAutoevaluacionesDeUsuario(Integer idUsuario, Pageable pageable);

    /**
     * Detalle de una autoevaluación: la de un emprendimiento propio o, para un ADMINISTRADOR, cualquiera
     * (403 si es ajena, 404 si no existe)
     */
    Page<OpcionRespuestaDTO> obtenerDetalleAutoevaluacion(Long idAutoevaluacion, Integer idUsuario,
                                                          boolean esAdministrador, Pageable pageable);


}
