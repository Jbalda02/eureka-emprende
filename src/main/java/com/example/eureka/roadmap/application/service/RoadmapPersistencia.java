package com.example.eureka.roadmap.application.service;

import com.example.eureka.roadmap.domain.model.RoadmapVersion;
import com.example.eureka.roadmap.port.out.IRoadmapVersionRepository;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guarda una versión nueva en una sola transacción: la vigente anterior deja de serlo (se conserva como
 * histórico, RF-14) y la nueva queda vigente. Va aparte del servicio para que la llamada a la IA, que es
 * lenta, no ocurra dentro de la transacción.
 */
@Component
@RequiredArgsConstructor
public class RoadmapPersistencia {

    private final IRoadmapVersionRepository versiones;

    /**
     * @throws BusinessException 409 CONFLICTO si otra generación del mismo emprendimiento terminó antes
     */
    @Transactional
    public RoadmapVersion guardarNueva(RoadmapVersion nueva) {
        try {
            versiones.findFirstByIdEmprendimientoAndVigenteTrue(nueva.getIdEmprendimiento()).ifPresent(anterior -> {
                anterior.setVigente(false);
                // Antes del INSERT: el índice único parcial admite una sola versión vigente
                versiones.saveAndFlush(anterior);
            });
            return versiones.saveAndFlush(nueva);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(HttpStatus.CONFLICT, CodigoError.CONFLICTO,
                    "Se generó otro roadmap para este emprendimiento al mismo tiempo. Vuelve a consultarlo.", e);
        }
    }
}
