package com.example.eureka.shared.storage.imagen;

/**
 * Lee la etiqueta EXIF de orientación (0x0112) de un JPEG sin dependencias externas. Los teléfonos
 * guardan la foto "acostada" y marcan con esta etiqueta cómo girarla; al volver a codificar la imagen se
 * pierde el EXIF, así que hay que aplicar el giro antes. Ante cualquier dato inesperado devuelve 1
 * (sin giro): nunca falla por un EXIF dañado.
 */
final class OrientacionExif {

    static final int SIN_GIRO = 1;
    private static final int ETIQUETA_ORIENTACION = 0x0112;

    private OrientacionExif() {
    }

    static int leer(byte[] jpeg) {
        try {
            return buscarEnSegmentos(jpeg);
        } catch (RuntimeException e) {
            return SIN_GIRO;
        }
    }

    private static int buscarEnSegmentos(byte[] b) {
        if (b == null || b.length < 4 || u8(b, 0) != 0xFF || u8(b, 1) != 0xD8) {
            return SIN_GIRO;
        }
        int pos = 2;
        while (pos + 4 <= b.length) {
            if (u8(b, pos) != 0xFF) {
                return SIN_GIRO;
            }
            int marcador = u8(b, pos + 1);
            if (marcador == 0xFF) {
                pos++;
                continue;
            }
            if (marcador == 0xDA || marcador == 0xD9) {
                // Comienzo de los datos de imagen o fin del archivo: ya no hay más metadatos
                return SIN_GIRO;
            }
            int largo = u16(b, pos + 2, false);
            if (largo < 2 || pos + 2 + largo > b.length) {
                return SIN_GIRO;
            }
            int inicio = pos + 4;
            int fin = pos + 2 + largo;
            if (marcador == 0xE1 && fin - inicio >= 14 && esCabeceraExif(b, inicio)) {
                int orientacion = buscarEnTiff(b, inicio + 6, fin);
                if (orientacion != 0) {
                    return orientacion;
                }
            }
            pos = fin;
        }
        return SIN_GIRO;
    }

    private static boolean esCabeceraExif(byte[] b, int i) {
        return b[i] == 'E' && b[i + 1] == 'x' && b[i + 2] == 'i' && b[i + 3] == 'f' && b[i + 4] == 0 && b[i + 5] == 0;
    }

    /** @return la orientación (1 a 8) o 0 si no está */
    private static int buscarEnTiff(byte[] b, int tiff, int fin) {
        boolean littleEndian;
        if (b[tiff] == 'I' && b[tiff + 1] == 'I') {
            littleEndian = true;
        } else if (b[tiff] == 'M' && b[tiff + 1] == 'M') {
            littleEndian = false;
        } else {
            return 0;
        }
        if (u16(b, tiff + 2, littleEndian) != 42) {
            return 0;
        }
        long desplazamiento = u32(b, tiff + 4, littleEndian);
        if (desplazamiento < 8 || tiff + desplazamiento + 2 > fin) {
            return 0;
        }
        int ifd = (int) (tiff + desplazamiento);
        int entradas = u16(b, ifd, littleEndian);
        for (int i = 0; i < entradas; i++) {
            int entrada = ifd + 2 + i * 12;
            if (entrada + 12 > fin) {
                return 0;
            }
            if (u16(b, entrada, littleEndian) == ETIQUETA_ORIENTACION) {
                // Tipo SHORT: el valor ocupa los dos primeros bytes del campo de valor
                int valor = u16(b, entrada + 8, littleEndian);
                return valor >= 1 && valor <= 8 ? valor : 0;
            }
        }
        return 0;
    }

    private static int u8(byte[] b, int i) {
        return b[i] & 0xFF;
    }

    private static int u16(byte[] b, int i, boolean littleEndian) {
        return littleEndian ? u8(b, i) | (u8(b, i + 1) << 8) : (u8(b, i) << 8) | u8(b, i + 1);
    }

    private static long u32(byte[] b, int i, boolean littleEndian) {
        return littleEndian
                ? (u8(b, i) | (u8(b, i + 1) << 8) | (u8(b, i + 2) << 16) | ((long) u8(b, i + 3) << 24))
                : (((long) u8(b, i) << 24) | (u8(b, i + 1) << 16) | (u8(b, i + 2) << 8) | u8(b, i + 3));
    }
}
