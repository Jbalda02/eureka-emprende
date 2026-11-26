package com.example.eureka.shared.exception;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** La ruta que va al log de errores nunca lleva el token de un QR (RNF-15) */
class RutaSinSecretosTest {

    @ParameterizedTest
    @CsvSource({
            "/v1/qr/3f0c2a8e-5b1d-4c7e-9a2f-6d8e1b4c7a90, /v1/qr/****",
            "/v1/qr/CUALQUIER-COSA, /v1/qr/****",
            "/v1/qr/emprendimiento/5, /v1/qr/emprendimiento/5",
            "/v1/qr/emprendimiento/5/regenerar, /v1/qr/emprendimiento/5/regenerar",
            "/v1/qr/emprendimiento, /v1/qr/emprendimiento",
            "/v1/qr/emprendimientox, /v1/qr/****",
            "/v1/emprendimientos/5/publico, /v1/emprendimientos/5/publico"
    })
    void enmascaraSoloElTokenDelQr(String ruta, String esperada) {
        assertThat(GlobalExceptionHandler.rutaSinSecretos(ruta)).isEqualTo(esperada);
    }
}
