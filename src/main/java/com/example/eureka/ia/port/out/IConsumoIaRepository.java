package com.example.eureka.ia.port.out;

import com.example.eureka.ia.domain.model.ConsumoIa;
import com.example.eureka.ia.domain.model.ModuloIa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface IConsumoIaRepository extends JpaRepository<ConsumoIa, Long> {

    /** Usos de un módulo por un usuario desde una fecha (límite de RF-21) */
    long countByIdUsuarioAndModuloAndFechaAfter(Integer idUsuario, ModuloIa modulo, Instant desde);

    /** El uso más antiguo dentro de la ventana: cuando sale de ella se libera un mensaje */
    Optional<ConsumoIa> findFirstByIdUsuarioAndModuloAndFechaAfterOrderByFechaAsc(Integer idUsuario, ModuloIa modulo,
                                                                                  Instant desde);

    /**
     * Consumo agrupado por día (en la zona horaria dada), módulo, proveedor, modelo y resultado, para el
     * reporte del administrador. Solo lectura y solo totales: no expone usuarios ni contenido.
     */
    @Query(value = """
            select to_char(c.fecha at time zone :zona, 'YYYY-MM-DD') as dia,
                   c.modulo as modulo, c.proveedor as proveedor, c.modelo as modelo, c.resultado as resultado,
                   count(*) as llamadas,
                   coalesce(sum(c.tokens_entrada), 0) as "tokensEntrada",
                   coalesce(sum(c.tokens_salida), 0) as "tokensSalida"
            from consumos_ia c
            where c.fecha >= :desde and c.fecha < :hasta
            group by 1, 2, 3, 4, 5
            """, nativeQuery = true)
    List<ConsumoAgrupadoIa> agruparConsumo(@Param("desde") Instant desde, @Param("hasta") Instant hasta,
                                           @Param("zona") String zona);

    /** Usuarios distintos que usaron la IA en el rango */
    @Query(value = "select count(distinct c.id_usuario) from consumos_ia c where c.fecha >= :desde and c.fecha < :hasta",
            nativeQuery = true)
    long contarUsuarios(@Param("desde") Instant desde, @Param("hasta") Instant hasta);

    /** Una fila del consumo agrupado */
    interface ConsumoAgrupadoIa {
        String getDia();

        String getModulo();

        String getProveedor();

        String getModelo();

        String getResultado();

        Long getLlamadas();

        Long getTokensEntrada();

        Long getTokensSalida();
    }
}
