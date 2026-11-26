package com.example.eureka.solicitudes.port.out;

import com.example.eureka.solicitudes.domain.model.EstadoSolicitudConverter;
import com.example.eureka.solicitudes.domain.model.SolicitudAprobacion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;

@Repository
public interface ISolicitudAprobacionRepository extends JpaRepository<SolicitudAprobacion, Integer> {

    /**
     * Solicitudes en un estado, de la más antigua a la más reciente. Incluye los valores heredados que
     * {@link EstadoSolicitudConverter} lee como ese estado (EN_REVISION también trae 'REVISION'). El orden
     * es siempre por fecha de solicitud: se ignora el orden del {@code Pageable}, porque en una consulta
     * nativa los nombres de propiedad de Java no son columnas.
     */
    default Page<SolicitudAprobacion> findByEstadoSolicitudOrderByFechaSolicitudAsc(
            SolicitudAprobacion.EstadoSolicitud estado,
            Pageable pageable
    ) {
        Pageable sinOrden = pageable.isPaged()
                ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())
                : Pageable.unpaged();
        return buscarPorValoresDeEstado(EstadoSolicitudConverter.valoresEnBase(estado), sinOrden);
    }

    @Query(value = "SELECT * FROM public.solicitudes_aprobacion WHERE estado_solicitud IN (:valores) " +
            "ORDER BY fecha_solicitud ASC, id_solicitud ASC",
            countQuery = "SELECT count(*) FROM public.solicitudes_aprobacion WHERE estado_solicitud IN (:valores)",
            nativeQuery = true)
    Page<SolicitudAprobacion> buscarPorValoresDeEstado(@Param("valores") Collection<String> valores, Pageable pageable);

    /**
     * Solicitud activa (pendiente o en revisión) más reciente. Consulta nativa para incluir también el
     * valor heredado 'REVISION', que {@code EstadoSolicitudConverter} lee como EN_REVISION
     */
    @Query(value = "SELECT * FROM public.solicitudes_aprobacion WHERE id_emprendimiento = :emprendimientoId " +
            "AND estado_solicitud IN ('PENDIENTE', 'EN_REVISION', 'REVISION') " +
            "ORDER BY fecha_solicitud DESC, id_solicitud DESC LIMIT 1", nativeQuery = true)
    Optional<SolicitudAprobacion> findSolicitudActivaByEmprendimientoId(
            @Param("emprendimientoId") Integer emprendimientoId
    );

}