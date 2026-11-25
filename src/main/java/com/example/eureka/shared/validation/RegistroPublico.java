package com.example.eureka.shared.validation;

/**
 * Grupo de Bean Validation del registro público (POST /v1/auth/register). Las restricciones de un DTO
 * compartido que solo exige el registro se declaran con este grupo, para no afectar a los demás
 * endpoints que reciben el mismo DTO.
 */
public interface RegistroPublico {
}
