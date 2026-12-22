package com.example.eureka.ia.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Tabla de precios de referencia de los modelos de IA, en USD por millón de tokens (entrada y salida), para
 * estimar el costo del consumo en el panel de administración. No es la factura del proveedor: los precios
 * cambian y se configuran en AI_PRECIOS sin tocar código.
 *
 * <p>Formato: {@code modelo:entrada:salida} separados por coma, p. ej.
 * {@code claude-haiku-5-5:0.10:0.50,claude-sonnet-5-5:2:10}. Un modelo devuelto con sufijo de fecha
 * (claude-haiku-5-5-20261001) usa el precio del prefijo más largo que coincida.
 */
public final class PreciosIa {

    /** Precios publicados por Anthropic (diciembre de 2026); Haiku 5.5 con prompts de hasta 100K tokens */
    public static final String POR_DEFECTO =
            "claude-haiku-5-5:0.10:0.50,claude-sonnet-5-5:2:10,claude-opus-5-5:4:20,claude-fable-5-2:8:40";

    private static final BigDecimal UN_MILLON = BigDecimal.valueOf(1_000_000);
    /** Seis decimales: el costo de una llamada a Haiku es de fracciones de centavo */
    private static final int ESCALA = 6;

    private final List<PrecioModeloIa> precios;

    public PreciosIa(List<PrecioModeloIa> precios) {
        // Primero los nombres más largos para que gane el prefijo más específico
        this.precios = precios.stream()
                .sorted(Comparator.comparingInt((PrecioModeloIa p) -> p.modelo().length()).reversed())
                .toList();
    }

    /**
     * Lee la configuración; vacía, usa {@link #POR_DEFECTO}. Ignora las entradas mal formadas para no
     * impedir el arranque
     */
    public static PreciosIa desde(String configuracion) {
        if (configuracion == null || configuracion.isBlank()) {
            configuracion = POR_DEFECTO;
        }
        List<PrecioModeloIa> lista = new ArrayList<>();
        for (String entrada : configuracion.split(",")) {
            String[] partes = entrada.trim().split(":");
            if (partes.length != 3 || partes[0].isBlank()) {
                continue;
            }
            try {
                BigDecimal entradaMillon = new BigDecimal(partes[1].trim());
                BigDecimal salidaMillon = new BigDecimal(partes[2].trim());
                if (entradaMillon.signum() >= 0 && salidaMillon.signum() >= 0) {
                    lista.add(new PrecioModeloIa(partes[0].trim().toLowerCase(Locale.ROOT), entradaMillon,
                            salidaMillon));
                }
            } catch (NumberFormatException e) {
                // entrada ignorada
            }
        }
        return new PreciosIa(lista);
    }

    public List<PrecioModeloIa> todos() {
        return precios;
    }

    /** Precio del modelo, o vacío si no está en la tabla */
    public Optional<PrecioModeloIa> de(String modelo) {
        if (modelo == null || modelo.isBlank()) {
            return Optional.empty();
        }
        String buscado = modelo.trim().toLowerCase(Locale.ROOT);
        return precios.stream().filter(p -> buscado.equals(p.modelo()) || buscado.startsWith(p.modelo() + "-"))
                .findFirst();
    }

    /** Costo de los tokens con el precio dado */
    public static BigDecimal costo(PrecioModeloIa precio, long tokensEntrada, long tokensSalida) {
        BigDecimal entrada = precio.entradaPorMillon().multiply(BigDecimal.valueOf(tokensEntrada));
        BigDecimal salida = precio.salidaPorMillon().multiply(BigDecimal.valueOf(tokensSalida));
        return entrada.add(salida).divide(UN_MILLON, ESCALA, RoundingMode.HALF_UP);
    }

    public record PrecioModeloIa(String modelo, BigDecimal entradaPorMillon, BigDecimal salidaPorMillon) {
    }
}
