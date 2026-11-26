package com.example.eureka.entrepreneurship.domain.model;

/**
 * Estado del código QR de un emprendimiento (RF-06, RF-10). Solo un QR ACTIVO resuelve; los mismos
 * valores admite la restricción {@code ck_emprendimiento_qr_estado} de la base.
 */
public enum EstadoQr {
    ACTIVO,
    SUSPENDIDO,
    REVOCADO
}
