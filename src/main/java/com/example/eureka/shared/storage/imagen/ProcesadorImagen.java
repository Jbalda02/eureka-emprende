package com.example.eureka.shared.storage.imagen;

import com.example.eureka.shared.exception.BusinessException;
import org.springframework.stereotype.Component;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Iterator;
import java.util.Locale;

/**
 * Procesa la foto de perfil (RF-01) solo con la JDK (javax.imageio), sin dependencias nuevas:
 * <ul>
 *   <li>Comprueba por el CONTENIDO que sea JPEG o PNG (no basta el tipo declarado).</li>
 *   <li>Rechaza imágenes de más de {@link #LADO_MAXIMO_ENTRADA} px por lado y decodifica con
 *       submuestreo, para no cargar en memoria una imagen enorme.</li>
 *   <li>Endereza según la orientación EXIF (fotos de teléfono).</li>
 *   <li>Reduce la foto a {@link #LADO_MAXIMO_FOTO} px y genera una miniatura cuadrada de
 *       {@link #LADO_MINIATURA} px (recorte centrado).</li>
 *   <li>Vuelve a codificar: se pierden los metadatos (EXIF, GPS, cámara), por RNF-17.</li>
 * </ul>
 */
@Component
public class ProcesadorImagen {

    public static final int LADO_MAXIMO_ENTRADA = 8000;
    public static final int LADO_MAXIMO_FOTO = 800;
    public static final int LADO_MINIATURA = 128;

    static final String MENSAJE_INVALIDA = "La foto debe ser una imagen JPEG o PNG válida";
    static final String MENSAJE_DEMASIADO_GRANDE = "La foto no puede superar los 8000 píxeles por lado";

    private static final float CALIDAD_JPEG = 0.85f;

    /**
     * Resultado: la foto reducida, su miniatura y el tipo de ambas ("image/jpeg" o "image/png")
     */
    public record ImagenProcesada(byte[] foto, byte[] miniatura, String contentType) {
    }

    public ImagenProcesada procesarFotoPerfil(byte[] contenido) {
        if (contenido == null || contenido.length == 0) {
            throw new BusinessException(MENSAJE_INVALIDA);
        }
        Leida leida = leer(contenido);
        BufferedImage imagen = leida.png ? leida.imagen : enderezar(leida.imagen, OrientacionExif.leer(contenido));
        boolean conAlfa = leida.png && imagen.getColorModel().hasAlpha();

        BufferedImage foto = reducirParaCaber(imagen, LADO_MAXIMO_FOTO, conAlfa);
        BufferedImage miniatura = miniaturaCuadrada(imagen, LADO_MINIATURA, conAlfa);

        String formato = leida.png ? "png" : "jpeg";
        return new ImagenProcesada(codificar(foto, formato), codificar(miniatura, formato),
                leida.png ? "image/png" : "image/jpeg");
    }

    // ---------------------------------------------------------------- lectura

    private record Leida(BufferedImage imagen, boolean png) {
    }

    private static Leida leer(byte[] contenido) {
        try (ImageInputStream entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(contenido))) {
            if (entrada == null) {
                throw new BusinessException(MENSAJE_INVALIDA);
            }
            Iterator<ImageReader> lectores = ImageIO.getImageReaders(entrada);
            if (!lectores.hasNext()) {
                throw new BusinessException(MENSAJE_INVALIDA);
            }
            ImageReader lector = lectores.next();
            try {
                String formato = lector.getFormatName().toLowerCase(Locale.ROOT);
                boolean png = formato.equals("png");
                if (!png && !formato.equals("jpeg") && !formato.equals("jpg")) {
                    throw new BusinessException(MENSAJE_INVALIDA);
                }
                lector.setInput(entrada, true, true);
                int ancho = lector.getWidth(0);
                int alto = lector.getHeight(0);
                if (ancho <= 0 || alto <= 0) {
                    throw new BusinessException(MENSAJE_INVALIDA);
                }
                if (ancho > LADO_MAXIMO_ENTRADA || alto > LADO_MAXIMO_ENTRADA) {
                    throw new BusinessException(MENSAJE_DEMASIADO_GRANDE);
                }
                // Submuestreo: basta con que el lado mayor decodificado duplique al de la foto final
                int factor = Math.max(1, Math.max(ancho, alto) / (LADO_MAXIMO_FOTO * 2));
                ImageReadParam parametros = lector.getDefaultReadParam();
                parametros.setSourceSubsampling(factor, factor, 0, 0);
                BufferedImage imagen = lector.read(0, parametros);
                if (imagen == null) {
                    throw new BusinessException(MENSAJE_INVALIDA);
                }
                return new Leida(imagen, png);
            } finally {
                lector.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof BusinessException negocio) {
                throw negocio;
            }
            // Contenido dañado o variante no soportada (por ejemplo, JPEG CMYK)
            throw new BusinessException(MENSAJE_INVALIDA, e);
        }
    }

    // ---------------------------------------------------------------- transformaciones

    /**
     * Aplica la orientación EXIF (1 a 8) para que la imagen quede derecha al perder los metadatos
     */
    static BufferedImage enderezar(BufferedImage imagen, int orientacion) {
        if (orientacion < 2 || orientacion > 8) {
            return imagen;
        }
        int w = imagen.getWidth();
        int h = imagen.getHeight();
        // Constructor: AffineTransform(m00, m10, m01, m11, m02, m12): x' = m00 x + m01 y + m02; y' = m10 x + m11 y + m12
        AffineTransform t = switch (orientacion) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);   // espejo horizontal
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);  // 180°
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);   // espejo vertical
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);    // transpuesta
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);   // 90° horario
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);  // transversa
            default -> new AffineTransform(0, -1, 1, 0, 0, w);  // 8: 90° antihorario
        };
        boolean girada = orientacion >= 5;
        BufferedImage destino = new BufferedImage(girada ? h : w, girada ? w : h, tipoDe(imagen.getColorModel().hasAlpha()));
        Graphics2D g = destino.createGraphics();
        try {
            g.drawImage(imagen, t, null);
        } finally {
            g.dispose();
        }
        return destino;
    }

    /** Reduce (nunca amplía) para que el lado mayor no pase de {@code ladoMaximo} */
    static BufferedImage reducirParaCaber(BufferedImage imagen, int ladoMaximo, boolean conAlfa) {
        int w = imagen.getWidth();
        int h = imagen.getHeight();
        double escala = Math.min(1.0, (double) ladoMaximo / Math.max(w, h));
        int nuevoAncho = Math.max(1, (int) Math.round(w * escala));
        int nuevoAlto = Math.max(1, (int) Math.round(h * escala));
        return escalar(imagen, nuevoAncho, nuevoAlto, conAlfa);
    }

    /** Recorte cuadrado centrado y escalado a {@code lado} x {@code lado} */
    static BufferedImage miniaturaCuadrada(BufferedImage imagen, int lado, boolean conAlfa) {
        int w = imagen.getWidth();
        int h = imagen.getHeight();
        int corte = Math.min(w, h);
        BufferedImage cuadrada = imagen.getSubimage((w - corte) / 2, (h - corte) / 2, corte, corte);
        return escalar(cuadrada, Math.min(lado, corte), Math.min(lado, corte), conAlfa);
    }

    /**
     * Escalado por pasos de a la mitad (mejor calidad que un único salto grande) y luego al tamaño
     * final. El resultado siempre es una imagen RGB (o ARGB si conserva la transparencia)
     */
    private static BufferedImage escalar(BufferedImage origen, int ancho, int alto, boolean conAlfa) {
        BufferedImage actual = origen;
        int w = origen.getWidth();
        int h = origen.getHeight();
        do {
            w = Math.max(ancho, w / 2 >= ancho ? w / 2 : ancho);
            h = Math.max(alto, h / 2 >= alto ? h / 2 : alto);
            actual = dibujar(actual, w, h, conAlfa);
        } while (w != ancho || h != alto);
        return actual;
    }

    private static BufferedImage dibujar(BufferedImage origen, int ancho, int alto, boolean conAlfa) {
        BufferedImage destino = new BufferedImage(ancho, alto, tipoDe(conAlfa));
        Graphics2D g = destino.createGraphics();
        try {
            if (!conAlfa) {
                // JPEG no tiene transparencia: lo transparente queda blanco, no negro
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, ancho, alto);
            }
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.drawImage(origen, 0, 0, ancho, alto, null);
        } finally {
            g.dispose();
        }
        return destino;
    }

    private static int tipoDe(boolean conAlfa) {
        return conAlfa ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
    }

    // ---------------------------------------------------------------- escritura

    private static byte[] codificar(BufferedImage imagen, String formato) {
        try {
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            if (formato.equals("png")) {
                if (!ImageIO.write(imagen, "png", salida)) {
                    throw new IOException("No hay codificador PNG");
                }
                return salida.toByteArray();
            }
            ImageWriter escritor = ImageIO.getImageWritersByFormatName("jpeg").next();
            try (ImageOutputStream destino = ImageIO.createImageOutputStream(salida)) {
                escritor.setOutput(destino);
                ImageWriteParam parametros = escritor.getDefaultWriteParam();
                parametros.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                parametros.setCompressionQuality(CALIDAD_JPEG);
                escritor.write(null, new IIOImage(imagen, null, null), parametros);
            } finally {
                escritor.dispose();
            }
            return salida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo codificar la imagen", e);
        }
    }
}
