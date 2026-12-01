package com.example.eureka.entrepreneurship.port.in;

import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.shared.util.CustomUserDetails;

/**
 * Código QR permanente de cada emprendimiento (RF-06, RF-07, RF-09). Contrato: docs/api/qr.md.
 */
public interface EmprendimientoQrService {

    /**
     * Token del QR del emprendimiento, para que el dueño o un ADMINISTRADOR lo muestre o lo imprima.
     * Si el emprendimiento está publicado y todavía no tiene QR, lo crea.
     *
     * @throws com.example.eureka.shared.exception.RecursoNoEncontradoException 404 si no existe
     * @throws com.example.eureka.shared.exception.AccesoDenegadoException      403 si es de otro usuario
     * @throws com.example.eureka.shared.exception.BusinessException            410 QR_NO_DISPONIBLE si no está
     *                                                                          publicado o el QR no está activo
     */
    String obtenerToken(Integer idEmprendimiento, CustomUserDetails usuario);

    /**
     * Resuelve el token de un QR escaneado (público).
     *
     * @return id del emprendimiento
     * @throws com.example.eureka.shared.exception.RecursoNoEncontradoException 404 si el token no tiene formato
     *                                                                          UUID o no existe
     * @throws com.example.eureka.shared.exception.BusinessException            410 QR_NO_DISPONIBLE si el QR no
     *                                                                          está activo o el emprendimiento no
     *                                                                          está publicado
     */
    Integer resolverToken(String token);

    /**
     * Igual que {@link #resolverToken}, con el formulario de valoración que corresponde al tipo del
     * emprendimiento y su nombre (T4.3). Mismos errores
     */
    com.example.eureka.entrepreneurship.infrastructure.dto.response.QrResolucionDTO resolver(String token);

    /** Crea el QR del emprendimiento si todavía no tiene uno (al aprobarlo). {@code idUsuario} solo va al log */
    void crearSiNoExiste(Emprendimientos emprendimiento, Integer idUsuario);

    /**
     * Reemplaza el token del QR por uno nuevo (el anterior deja de resolver) y lo deja ACTIVO. Mismas
     * reglas de acceso y de estado que {@link #obtenerToken}.
     *
     * @return el token nuevo
     */
    String regenerar(Integer idEmprendimiento, CustomUserDetails usuario);
}
