package com.example.eureka.ia.port.out;

import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Consultas de solo lectura de los indicadores de un emprendimiento (T5.3, RF-12, RF-19). Solo devuelven
 * agregados: nunca datos de quienes valoraron (RNF-17).
 */
public interface IIndicadoresIaRepository extends Repository<Emprendimientos, Integer> {

    /** Emprendimientos del usuario (RF-19: el contexto se filtra por el usuario autenticado) */
    List<Emprendimientos> findByUsuarios_IdOrderByIdAsc(Integer idUsuario);

    @Query("select coalesce(sum(m.vistas), 0) from MetricasGenerales m where m.emprendimientos.id = :id")
    Long sumarVisualizaciones(@Param("id") Integer idEmprendimiento);

    @Query("""
            select count(r) from Respuesta r
            where r.emprendimientos.id = :id and (r.esAutoEvaluacion = false or r.esAutoEvaluacion is null)
            """)
    long contarValoraciones(@Param("id") Integer idEmprendimiento);

    /** Promedio de las respuestas en estrellas (preguntas ESCALA de 5) de las valoraciones, como PromedioValoracion */
    @Query("""
            select avg(o.valorescala * 1.0) from OpcionRespuesta o
            where o.respuesta.emprendimientos.id = :id
              and (o.respuesta.esAutoEvaluacion = false or o.respuesta.esAutoEvaluacion is null)
              and upper(o.pregunta.tipo) = 'ESCALA' and o.pregunta.numeroRespuestas = 5
              and o.valorescala is not null
            """)
    Double promedioEstrellas(@Param("id") Integer idEmprendimiento);

    @Query("select count(r) from Respuesta r where r.emprendimientos.id = :id and r.esAutoEvaluacion = true")
    long contarAutoevaluaciones(@Param("id") Integer idEmprendimiento);

    /** Autoevaluaciones de la más reciente a la más antigua (se pide la primera página de 1) */
    @Query("""
            select r.id from Respuesta r
            where r.emprendimientos.id = :id and r.esAutoEvaluacion = true
            order by r.fechaRespuesta desc, r.id desc
            """)
    List<Integer> idsAutoevaluaciones(@Param("id") Integer idEmprendimiento, Pageable pagina);

    @Query("select max(r.fechaRespuesta) from Respuesta r where r.emprendimientos.id = :id and r.esAutoEvaluacion = true")
    LocalDateTime fechaUltimaAutoevaluacion(@Param("id") Integer idEmprendimiento);

    @Query("select count(em) from EmprendimientoMultimedia em where em.emprendimiento.id = :id")
    long contarImagenes(@Param("id") Integer idEmprendimiento);

    @Query("""
            select count(q) from EmprendimientoQr q
            where q.emprendimiento.id = :id
              and q.estadoQr = com.example.eureka.entrepreneurship.domain.model.EstadoQr.ACTIVO
            """)
    long contarQrActivos(@Param("id") Integer idEmprendimiento);
}
