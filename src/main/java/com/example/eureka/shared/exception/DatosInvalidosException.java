package com.example.eureka.shared.exception;

import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * Un dato del cuerpo es inválido por una regla que Bean Validation no expresa (por ejemplo, una fecha
 * mínima): 400 DATOS_INVALIDOS con el campo en {@code errores}, igual que un {@code @Valid} fallido
 */
public class DatosInvalidosException extends BusinessException {

    private final transient List<RespuestaError.ErrorDeCampo> errores;

    public DatosInvalidosException(String campo, String mensaje) {
        super(HttpStatus.BAD_REQUEST, CodigoError.DATOS_INVALIDOS, mensaje);
        this.errores = List.of(new RespuestaError.ErrorDeCampo(campo, mensaje));
    }

    /** Varios campos inválidos a la vez; el mensaje une los de cada campo con ". " */
    public DatosInvalidosException(List<RespuestaError.ErrorDeCampo> errores) {
        super(HttpStatus.BAD_REQUEST, CodigoError.DATOS_INVALIDOS, errores.stream()
                .map(RespuestaError.ErrorDeCampo::mensaje).distinct()
                .collect(java.util.stream.Collectors.joining(". ")));
        this.errores = List.copyOf(errores);
    }

    public List<RespuestaError.ErrorDeCampo> getErrores() {
        return errores;
    }
}
