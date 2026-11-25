package com.example.eureka.shared.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Component
@Slf4j
public class JwtTokenUtil {

    private final long JWT_TOKEN_VALIDITY = 5 * 60 * 60 * 1000; // 5 horas

    /** Vigencia de cada token, también del renovado (RF-39) */
    public static final Duration VIGENCIA = Duration.ofHours(5);

    /**
     * Momento del login original (segundos desde 1970). Se conserva en cada renovación para acotar la
     * duración máxima de la sesión (RF-39)
     */
    public static final String CLAIM_INICIO_SESION = "inicio_sesion";

    @Value("${jwt.secret}")
    private String secret;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes());
    }

    public String generateToken(UserDetails userDetails) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("username", userDetails.getUsername());
        claims.put("rol", userDetails.getAuthorities());
        claims.put(CLAIM_INICIO_SESION, System.currentTimeMillis() / 1000);
        return doGenerateToken(claims, userDetails.getUsername());
    }

    /**
     * Token renovado (RF-39): conserva el inicio de sesión original y vence en {@code expiracion}
     */
    public String generarTokenRenovado(UserDetails userDetails, Instant inicioSesion, Instant emision,
                                       Instant expiracion) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("username", userDetails.getUsername());
        claims.put("rol", userDetails.getAuthorities());
        claims.put(CLAIM_INICIO_SESION, inicioSesion.getEpochSecond());
        return Jwts.builder()
                .claims(claims)
                .subject(userDetails.getUsername())
                .issuedAt(Date.from(emision))
                .expiration(Date.from(expiracion))
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * Inicio de la sesión: el claim {@link #CLAIM_INICIO_SESION} o, en los tokens emitidos antes de que
     * existiera, su fecha de emisión (iat)
     */
    public Instant getInicioSesion(String token) {
        Claims claims = getAllClaimsFromToken(token);
        Object inicio = claims.get(CLAIM_INICIO_SESION);
        if (inicio instanceof Number segundos) {
            return Instant.ofEpochSecond(segundos.longValue());
        }
        return claims.getIssuedAt() == null ? null : claims.getIssuedAt().toInstant();
    }

    private String doGenerateToken(Map<String, Object> claims, String username) {
        return Jwts.builder()
                .claims(claims)
                .subject(username)
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + JWT_TOKEN_VALIDITY))
                .signWith(getSigningKey())
                .compact();
    }

    public Claims getAllClaimsFromToken(String token) throws JwtException {
        try {
            return Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            log.warn("Token expirado: {}", e.getMessage());
            throw new JwtException("Token expirado", e);
        } catch (JwtException e) {
            log.warn("Token inválido: {}", e.getMessage());
            throw new JwtException("Token inválido", e);
        }
    }

    public <T> T getClaimFromToken(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = getAllClaimsFromToken(token);
        return claimsResolver.apply(claims);
    }

    public String getUsernameFromToken(String token) {
        return getClaimFromToken(token, Claims::getSubject);
    }

    /** Claim "iat": momento de emisión, con precisión de SEGUNDOS (el estándar JWT no guarda milisegundos) */
    public Date getIssuedAtDateFromToken(String token) {
        return getClaimFromToken(token, Claims::getIssuedAt);
    }

    public Date getExpirationDateFromToken(String token) {
        return getClaimFromToken(token, Claims::getExpiration);
    }

    private boolean isTokenExpired(String token) {
        try {
            final Date expiration = getExpirationDateFromToken(token);
            return expiration.before(new Date());
        } catch (ExpiredJwtException e) {
            return true;
        }
    }

    public boolean validateToken(String token, UserDetails userDetails) {
        try {
            final String username = getUsernameFromToken(token);
            return username.equals(userDetails.getUsername()) && !isTokenExpired(token);
        } catch (JwtException e) {
            log.error("Validación de token fallida: {}", e.getMessage());
            return false;
        }
    }
}