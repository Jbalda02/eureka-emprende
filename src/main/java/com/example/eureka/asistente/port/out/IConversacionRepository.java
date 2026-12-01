package com.example.eureka.asistente.port.out;

import com.example.eureka.asistente.domain.model.Conversacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IConversacionRepository extends JpaRepository<Conversacion, Long> {

    /** Las 50 conversaciones más recientes del usuario (RF-20) */
    List<Conversacion> findTop50ByIdUsuarioOrderByFechaActualizacionDescIdDesc(Integer idUsuario);
}
