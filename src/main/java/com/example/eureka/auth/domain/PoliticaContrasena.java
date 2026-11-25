package com.example.eureka.auth.domain;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Reglas mínimas de una contraseña nueva (RF-36): al menos 8 caracteres, al menos una letra y al
 * menos un número. El máximo son 72 BYTES en UTF-8, no 72 caracteres: es el límite de BCrypt, que
 * ignora lo que pase de ahí. Las letras con tilde y la ñ ocupan 2 bytes y los emojis 4, así que una
 * contraseña de menos de 72 caracteres puede superarlo. El mínimo de 8 sí se cuenta en caracteres.
 */
public final class PoliticaContrasena {

    public static final int LONGITUD_MINIMA = 8;
    public static final int BYTES_MAXIMOS = 72;

    public static final String MENSAJE_DEBIL =
            "La contraseña debe tener al menos 8 caracteres e incluir al menos una letra y un número";
    public static final String MENSAJE_DEMASIADO_LARGA =
            "La contraseña es demasiado larga. Puede tener hasta 72 caracteres sin tildes; "
                    + "las letras con tilde y la ñ cuentan como 2 y los emojis como 4";

    private static final Pattern LETRA = Pattern.compile("\\p{L}");
    private static final Pattern NUMERO = Pattern.compile("\\p{Nd}");

    private PoliticaContrasena() {
    }

    /**
     * Motivo por el que la contraseña no cumple la política; vacío si la cumple
     */
    public static Optional<String> incumplimiento(String contrasena) {
        if (contrasena == null
                || contrasena.codePointCount(0, contrasena.length()) < LONGITUD_MINIMA
                || !LETRA.matcher(contrasena).find()
                || !NUMERO.matcher(contrasena).find()) {
            return Optional.of(MENSAJE_DEBIL);
        }
        if (contrasena.getBytes(StandardCharsets.UTF_8).length > BYTES_MAXIMOS) {
            return Optional.of(MENSAJE_DEMASIADO_LARGA);
        }
        return Optional.empty();
    }
}
