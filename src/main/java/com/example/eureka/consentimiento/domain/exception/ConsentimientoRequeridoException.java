package com.example.eureka.consentimiento.domain.exception;

import com.example.eureka.consentimiento.domain.model.DocumentoConsentimientoIa;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import org.springframework.http.HttpStatus;

/**
 * Una función de IA se intentó usar sin consentimiento vigente del dueño de los datos (RF-38, RNF-16):
 * 403 CONSENTIMIENTO_REQUERIDO. Se lanza ANTES de contactar al proveedor.
 */
public class ConsentimientoRequeridoException extends BusinessException {

    public ConsentimientoRequeridoException() {
        super(HttpStatus.FORBIDDEN, CodigoError.CONSENTIMIENTO_REQUERIDO,
                "Para usar las funciones de inteligencia artificial, el emprendedor debe aceptar el consentimiento "
                        + "de tratamiento de datos (versión " + DocumentoConsentimientoIa.VERSION + ").");
    }
}
