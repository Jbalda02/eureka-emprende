package com.example.eureka.shared.storage.imagen;

import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.storage.imagen.ProcesadorImagen.ImagenProcesada;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Procesamiento de la foto de perfil (RF-01, RNF-17): tipo real, tamaño en píxeles, orientación EXIF,
 * reducción, miniatura y eliminación de metadatos.
 */
class ProcesadorImagenTest {

    private final ProcesadorImagen procesador = new ProcesadorImagen();

    @Test
    void unJpegGrandeSeReduceA800YGeneraUnaMiniaturaCuadradaDe128() throws IOException {
        ImagenProcesada resultado = procesador.procesarFotoPerfil(imagen(2000, 1000, "jpeg", false));

        assertThat(resultado.contentType()).isEqualTo("image/jpeg");
        BufferedImage foto = leer(resultado.foto());
        BufferedImage miniatura = leer(resultado.miniatura());
        assertThat(foto.getWidth()).isEqualTo(800);
        assertThat(foto.getHeight()).isEqualTo(400);
        assertThat(miniatura.getWidth()).isEqualTo(128);
        assertThat(miniatura.getHeight()).isEqualTo(128);
    }

    @Test
    void unPngConTransparenciaSigueSiendoPngConTransparencia() throws IOException {
        ImagenProcesada resultado = procesador.procesarFotoPerfil(imagen(1000, 500, "png", true));

        assertThat(resultado.contentType()).isEqualTo("image/png");
        assertThat(leer(resultado.foto()).getColorModel().hasAlpha()).isTrue();
        assertThat(leer(resultado.miniatura()).getColorModel().hasAlpha()).isTrue();
    }

    @Test
    void unaImagenPequenaNoSeAmplia() throws IOException {
        ImagenProcesada resultado = procesador.procesarFotoPerfil(imagen(50, 30, "png", false));

        assertThat(leer(resultado.foto()).getWidth()).isEqualTo(50);
        assertThat(leer(resultado.miniatura()).getWidth()).isEqualTo(30);
        assertThat(leer(resultado.miniatura()).getHeight()).isEqualTo(30);
    }

    @Test
    void laOrientacionExifDeUnTelefonoEnderezaLaFotoYSeEliminanLosMetadatos() throws IOException {
        byte[] jpeg = conOrientacionExif(imagen(200, 100, "jpeg", false), 6);
        assertThat(OrientacionExif.leer(jpeg)).isEqualTo(6);

        ImagenProcesada resultado = procesador.procesarFotoPerfil(jpeg);

        BufferedImage foto = leer(resultado.foto());
        // Girada 90°: el ancho y el alto se intercambian
        assertThat(foto.getWidth()).isEqualTo(100);
        assertThat(foto.getHeight()).isEqualTo(200);
        // RNF-17: la foto guardada ya no lleva EXIF
        assertThat(new String(resultado.foto(), StandardCharsets.ISO_8859_1)).doesNotContain("Exif");
        assertThat(OrientacionExif.leer(resultado.foto())).isEqualTo(OrientacionExif.SIN_GIRO);
    }

    @Test
    void unExifDanadoNoImpideProcesarLaFoto() throws IOException {
        byte[] jpeg = imagen(120, 80, "jpeg", false);
        byte[] danado = conOrientacionExif(jpeg, 6);
        danado[12] = 'X'; // rompe la cabecera TIFF "II"

        assertThat(OrientacionExif.leer(danado)).isEqualTo(OrientacionExif.SIN_GIRO);
        assertThat(leer(procesador.procesarFotoPerfil(danado).foto()).getWidth()).isEqualTo(120);
    }

    @Test
    void unGifSeRechazaAunqueSeaUnaImagen() throws IOException {
        assertThatThrownBy(() -> procesador.procesarFotoPerfil(imagen(100, 100, "gif", false)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(ProcesadorImagen.MENSAJE_INVALIDA);
    }

    @Test
    void unArchivoQueNoEsImagenSeRechaza() {
        byte[] texto = "<svg onload=alert(1)>no soy una imagen</svg>".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> procesador.procesarFotoPerfil(texto))
                .isInstanceOf(BusinessException.class)
                .hasMessage(ProcesadorImagen.MENSAJE_INVALIDA);
    }

    @Test
    void unContenidoVacioSeRechaza() {
        assertThatThrownBy(() -> procesador.procesarFotoPerfil(new byte[0]))
                .isInstanceOf(BusinessException.class);
    }

    /** Valores límite del lado: 8000 se acepta, 8001 se rechaza */
    @Test
    void unLadoDe8000SeAceptaYUnoDe8001SeRechaza() throws IOException {
        assertThat(procesador.procesarFotoPerfil(imagen(8000, 2, "png", false)).foto()).isNotEmpty();

        assertThatThrownBy(() -> procesador.procesarFotoPerfil(imagen(8001, 2, "png", false)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(ProcesadorImagen.MENSAJE_DEMASIADO_GRANDE);
    }

    // ---------------------------------------------------------------- utilidades

    static byte[] imagen(int ancho, int alto, String formato, boolean conAlfa) throws IOException {
        BufferedImage imagen = new BufferedImage(ancho, alto,
                conAlfa ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        var g = imagen.createGraphics();
        g.setColor(conAlfa ? new Color(255, 0, 0, 120) : Color.BLUE);
        g.fillRect(0, 0, ancho / 2, alto);
        g.dispose();
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ImageIO.write(imagen, formato, salida);
        return salida.toByteArray();
    }

    private static BufferedImage leer(byte[] contenido) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(contenido));
    }

    /** Inserta tras el SOI un segmento APP1 "Exif" (TIFF little endian) con la etiqueta de orientación */
    static byte[] conOrientacionExif(byte[] jpeg, int orientacion) {
        byte[] app1 = {
                (byte) 0xFF, (byte) 0xE1, 0x00, 0x22,              // APP1, largo 34
                'E', 'x', 'i', 'f', 0x00, 0x00,                     // cabecera Exif
                'I', 'I', 0x2A, 0x00, 0x08, 0x00, 0x00, 0x00,       // TIFF II, 42, IFD0 en 8
                0x01, 0x00,                                         // 1 entrada
                0x12, 0x01, 0x03, 0x00, 0x01, 0x00, 0x00, 0x00,     // 0x0112, SHORT, 1 valor
                (byte) orientacion, 0x00, 0x00, 0x00,               // valor
                0x00, 0x00, 0x00, 0x00                              // sin IFD siguiente
        };
        byte[] resultado = new byte[jpeg.length + app1.length];
        System.arraycopy(jpeg, 0, resultado, 0, 2);
        System.arraycopy(app1, 0, resultado, 2, app1.length);
        System.arraycopy(jpeg, 2, resultado, 2 + app1.length, jpeg.length - 2);
        return resultado;
    }
}
