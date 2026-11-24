package com.example.eureka.shared.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;

/**
 * Firma y verifica URLs de acceso temporal a archivos privados (RF-25, RNF-18).
 * La firma es un HMAC-SHA256 sobre la clave del archivo y su instante de expiración.
 */
@Slf4j
@Component
public class SignedUrlService {

    /** RNF-18: ninguna URL firmada puede durar más de 15 minutos */
    public static final Duration MAX_TTL = Duration.ofMinutes(15);

    private static final String ALGORITHM = "HmacSHA256";

    private final byte[] secret;
    private final Clock clock;

    @Autowired
    public SignedUrlService(@Value("${storage.signing-secret:}") String signingSecret) {
        this(signingSecret, Clock.systemUTC());
    }

    SignedUrlService(String signingSecret, Clock clock) {
        this.clock = clock;
        if (signingSecret == null || signingSecret.isBlank()) {
            log.warn("storage.signing-secret no está configurado: se usa un secreto aleatorio y las URLs firmadas "
                    + "dejarán de ser válidas al reiniciar la aplicación");
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            this.secret = random;
        } else {
            this.secret = signingSecret.getBytes(StandardCharsets.UTF_8);
        }
    }

    /**
     * Calcular el instante de expiración (epoch en segundos) acotando la vigencia a MAX_TTL
     */
    public long expiresAt(Duration ttl) {
        Duration effective = (ttl == null || ttl.isNegative() || ttl.isZero() || ttl.compareTo(MAX_TTL) > 0)
                ? MAX_TTL : ttl;
        return clock.instant().plus(effective).getEpochSecond();
    }

    public String sign(String key, long expiresAt) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret, ALGORITHM));
            byte[] digest = mac.doFinal((key + "\n" + expiresAt).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo firmar la URL", e);
        }
    }

    /**
     * Verificar que la firma corresponde a la clave y que la URL no ha expirado
     */
    public boolean isValid(String key, long expiresAt, String signature) {
        if (key == null || signature == null) {
            return false;
        }
        if (clock.instant().getEpochSecond() > expiresAt) {
            return false;
        }
        byte[] expected = sign(key, expiresAt).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, signature.getBytes(StandardCharsets.UTF_8));
    }
}
