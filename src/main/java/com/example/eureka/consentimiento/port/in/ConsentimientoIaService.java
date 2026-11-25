package com.example.eureka.consentimiento.port.in;

import com.example.eureka.consentimiento.domain.model.AlcanceConsentimiento;
import com.example.eureka.consentimiento.infrastructure.dto.response.DocumentoConsentimientoDTO;
import com.example.eureka.consentimiento.infrastructure.dto.response.EstadoConsentimientoDTO;
import com.example.eureka.consentimiento.infrastructure.dto.response.RegistroConsentimientoDTO;

import java.util.List;

/**
 * Consentimiento para el tratamiento de datos mediante IA (RF-38, RNF-16). Cada decisión se agrega al
 * historial; nunca se modifica ni se borra un registro.
 */
public interface ConsentimientoIaService {

    DocumentoConsentimientoDTO documentoVigente();

    EstadoConsentimientoDTO estado(Integer idUsuario);

    /**
     * @throws com.example.eureka.shared.exception.BusinessException 409
     *         CONSENTIMIENTO_VERSION_DESACTUALIZADA si la versión no es la actual
     */
    EstadoConsentimientoDTO registrar(Integer idUsuario, String version, boolean aceptado);

    /** Registra REVOCADO si había uno aceptado; si no, no cambia nada */
    EstadoConsentimientoDTO revocar(Integer idUsuario);

    List<RegistroConsentimientoDTO> historial(Integer idUsuario);

    /** Para auditoría (ADMINISTRADOR): 404 si el usuario no existe */
    List<RegistroConsentimientoDTO> historialDeUsuario(Integer idUsuario);

    /**
     * Punto de control obligatorio ANTES de enviar datos de un usuario a un proveedor externo de IA.
     *
     * @param idUsuarioTitular dueño de los datos que se enviarían
     * @param operacion        nombre de la operación para el log (RNF-15), p. ej. "generar_roadmap"
     * @throws com.example.eureka.consentimiento.domain.exception.ConsentimientoRequeridoException 403 si
     *         no hay un consentimiento vigente y completo de la versión actual que cubra el alcance
     */
    void exigirConsentimientoVigente(Integer idUsuarioTitular, AlcanceConsentimiento alcance, String operacion);
}
