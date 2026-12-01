package com.example.eureka.asistente.port.out;

import com.example.eureka.asistente.domain.model.MensajeAsistente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IMensajeAsistenteRepository extends JpaRepository<MensajeAsistente, Long> {

    List<MensajeAsistente> findByIdConversacionOrderByFechaAscIdAsc(Long idConversacion);

    /** Los 10 más recientes (del más nuevo al más viejo): historial que se envía al proveedor */
    List<MensajeAsistente> findTop10ByIdConversacionOrderByFechaDescIdDesc(Long idConversacion);

    long countByIdConversacion(Long idConversacion);
}
