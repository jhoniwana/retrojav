package collider.web;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Decodificador PNG en Java puro (color types 0/2/3/4/6, bit depths
 * 1/2/4/8/16, tRNS y entrelazado Adam7). Los recursos jpg del juego se
 * transcodifican a PNG en tiempo de build, así que con PNG basta.
 */
public final class Png {

    private Png() {
    }

    private static final int[] SIG = {137, 80, 78, 71, 13, 10, 26, 10};

    /** Ancho declarado en el IHDR (sin decodificar). */
public static int widthOf(byte[] data) {
        if (data == null || data.length < 24) return 1;
        int w = beInt(data, 16);
        return w > 0 ? w : 1;
    }

    // pasos Adam7: xStart, yStart, xStep, yStep
    private static final int[] PXS = {0, 4, 0, 2, 0, 1, 0};
    private static final int[] PYS = {0, 0, 4, 0, 2, 0, 1};
    private static final int[] PXSTEP = {8, 8, 4, 4, 2, 2, 1};
    private static final int[] PYSTEP = {8, 8, 8, 4, 4, 2, 2};

    /** Decodifica y devuelve pixels ARGB (0xAARRGGBB) en orden de filas. */
public static int[] decode(byte[] data) throws IOException {
        if (data == null || data.length < 8) throw err("PNG truncado");
        for (int i = 0; i < 8; i++) {
            if ((data[i] & 0xFF) != SIG[i]) throw err("firma PNG invalida");
        }
        int pos = 8;
        int w = 0, h = 0, bitDepth = 0, colorType = 0, interlace = 0;
        int[] palette = null;
        int[] trnsPalette = null;
        int trnsGray = -1;
        int[] trnsRgb = null;
        List<byte[]> idat = new ArrayList<>();
        int idatTotal = 0;

        while (pos + 8 <= data.length) {
            int len = beInt(data, pos);
            String type = new String(data, pos + 4, 4, "ISO-8859-1");
            int dpos = pos + 8;
            if (dpos + len + 4 > data.length) throw err("chunk fuera de rango");
            if (type.equals("IHDR")) {
                if (len < 13) throw err("IHDR corto");
                w = beInt(data, dpos);
                h = beInt(data, dpos + 4);
                bitDepth = data[dpos + 8] & 0xFF;
                colorType = data[dpos + 9] & 0xFF;
                int compression = data[dpos + 10] & 0xFF;
                int filter = data[dpos + 11] & 0xFF;
                interlace = data[dpos + 12] & 0xFF;
                if (compression != 0 || filter != 0) throw err("compresion/filtro PNG invalido");
                if (w <= 0 || h <= 0 || w > 4096 || h > 4096) throw err("dimensiones PNG invalidas");
            } else if (type.equals("PLTE")) {
                int n = len / 3;
                palette = new int[n];
                for (int i = 0; i < n; i++) {
                    palette[i] = 0xFF000000
                            | ((data[dpos + i * 3] & 0xFF) << 16)
                            | ((data[dpos + i * 3 + 1] & 0xFF) << 8)
                            | (data[dpos + i * 3 + 2] & 0xFF);
                }
            } else if (type.equals("tRNS")) {
                if (colorType == 3) {
                    trnsPalette = new int[len];
                    for (int i = 0; i < len; i++) trnsPalette[i] = data[dpos + i] & 0xFF;
                } else if (colorType == 0) {
                    trnsGray = beShort(data, dpos);
                } else if (colorType == 2) {
                    trnsRgb = new int[]{beShort(data, dpos), beShort(data, dpos + 2),
                            beShort(data, dpos + 4)};
                }
            } else if (type.equals("IDAT")) {
                byte[] chunk = new byte[len];
                System.arraycopy(data, dpos, chunk, 0, len);
                idat.add(chunk);
                idatTotal += len;
            } else if (type.equals("IEND")) {
                break;
            }
            pos = dpos + len + 4;
        }
        if (w == 0) throw err("sin IHDR");
        if (idatTotal == 0) throw err("sin IDAT");

        int channels = channelsOf(colorType);
        int bppBits = channels * bitDepth;
        if ((colorType == 3 && bitDepth > 8)
                || (colorType != 3 && bitDepth < 8 && colorType != 0))
            throw err("bitDepth/colorType no soportados");

        // concatenar IDAT
        byte[] zstream = new byte[idatTotal];
        int off = 0;
        for (byte[] c : idat) {
            System.arraycopy(c, 0, zstream, off, c.length);
            off += c.length;
        }
        // cabecera zlib (2 bytes) -> deflate crudo
        int zpos = 0;
        if (idatTotal >= 2 && (zstream[0] & 0x0F) == 8 && (zstream[0] & 0x80) == 0) {
            zpos = 2;
        }

        // tamano exacto del stream filtrado
        int expected;
        if (interlace == 0) {
            expected = h * (1 + (w * bppBits + 7) / 8);
        } else {
            expected = 0;
            for (int p = 0; p < 7; p++) {
                int pw = passW(w, p), ph = passH(h, p);
                if (pw > 0 && ph > 0) expected += ph * (1 + (pw * bppBits + 7) / 8);
            }
        }
        byte[] raw = new byte[expected + 64];
        int rawLen = Inflate.inflate(zstream, zpos, raw);
        if (rawLen < expected) throw err("inflate corto: " + rawLen + " < " + expected);

        // muestras por pixel-canal (orden completo de la imagen)
        int totalSamples = w * h * channels;
        int[] samples = new int[totalSamples];
        int rpos = 0;
        if (interlace == 0) {
            rpos = unpackPass(samples, w, h, raw, rpos, channels, bitDepth,
                    0, 0, 1, 1, w, h);
        } else {
            for (int p = 0; p < 7; p++) {
                int pw = passW(w, p), ph = passH(h, p);
                if (pw <= 0 || ph <= 0) continue;
                rpos = unpackPass(samples, w, h, raw, rpos, channels, bitDepth,
                        PXS[p], PYS[p], PXSTEP[p], PYSTEP[p], pw, ph);
            }
        }

        // convertir muestras -> ARGB
        int[] px = new int[w * h];
        if (colorType == 3) {
            if (palette == null) throw err("paleta ausente");
            for (int i = 0; i < w * h; i++) {
                int idx = samples[i];
                int c = idx < palette.length ? palette[idx] : 0;
                if (trnsPalette != null && idx < trnsPalette.length && trnsPalette[idx] == 0) {
                    c &= 0x00FFFFFF;
                }
                px[i] = c;
            }
        } else if (colorType == 0) {
            for (int i = 0; i < w * h; i++) {
                int g = samples[i];
                int c = 0xFF000000 | (g << 16) | (g << 8) | g;
                if (trnsGray >= 0 && g == trnsGray) c &= 0x00FFFFFF;
                px[i] = c;
            }
        } else if (colorType == 2) {
            for (int i = 0; i < w * h; i++) {
                int r = samples[i * 3], g = samples[i * 3 + 1], b = samples[i * 3 + 2];
                int c = 0xFF000000 | (r << 16) | (g << 8) | b;
                if (trnsRgb != null && r == trnsRgb[0] && g == trnsRgb[1] && b == trnsRgb[2]) {
                    c &= 0x00FFFFFF;
                }
                px[i] = c;
            }
        } else if (colorType == 4) {
            for (int i = 0; i < w * h; i++) {
                int g = samples[i * 2], a = samples[i * 2 + 1];
                px[i] = (a << 24) | (g << 16) | (g << 8) | g;
            }
        } else { // 6
            for (int i = 0; i < w * h; i++) {
                px[i] = (samples[i * 4 + 3] << 24) | (samples[i * 4] << 16)
                        | (samples[i * 4 + 1] << 8) | samples[i * 4 + 2];
            }
        }
        return px;
    }

    /**
     * Desfiltra una "pasada" (pantalla completa o paso Adam7) y escribe las
     * muestras en el array global. Devuelve la nueva posicion en raw.
     */
    private static int unpackPass(int[] samples, int fullW, int fullH, byte[] raw, int rpos,
                                  int channels, int bitDepth,
                                  int xStart, int yStart, int xStep, int yStep,
                                  int pw, int ph) throws IOException {
        int rowBytes = (pw * channels * bitDepth + 7) / 8;
        int bpp = bitDepth >= 8 ? channels * (bitDepth / 8) : 1;
        byte[] cur = new byte[rowBytes];
        byte[] prev = new byte[rowBytes];
        for (int y = 0; y < ph; y++) {
            int ft = raw[rpos++] & 0xFF;
            System.arraycopy(raw, rpos, cur, 0, rowBytes);
            rpos += rowBytes;
            unfilter(ft, cur, prev, bpp);
            // extraer muestras de la fila
            int fy = yStart + y * yStep;
            for (int x = 0; x < pw; x++) {
                int fx = xStart + x * xStep;
                int base = (fy * fullW + fx) * channels;
                for (int c = 0; c < channels; c++) {
                    samples[base + c] = sample(cur, x * channels + c, bitDepth);
                }
            }
            byte[] t = prev;
            prev = cur;
            cur = t;
        }
        return rpos;
    }

    private static void unfilter(int ft, byte[] cur, byte[] prev, int bpp) throws IOException {
        int n = cur.length;
        switch (ft) {
            case 0:
                break;
            case 1:
                for (int i = bpp; i < n; i++) cur[i] += cur[i - bpp];
                break;
            case 2:
                for (int i = 0; i < n; i++) cur[i] += prev[i];
                break;
            case 3:
                for (int i = 0; i < bpp; i++) cur[i] += (byte) ((prev[i] & 0xFF) >>> 1);
                for (int i = bpp; i < n; i++)
                    cur[i] += (byte) (((cur[i - bpp] & 0xFF) + (prev[i] & 0xFF)) >>> 1);
                break;
            case 4:
                for (int i = 0; i < bpp; i++) cur[i] += prev[i];
                for (int i = bpp; i < n; i++) {
                    int a = cur[i - bpp] & 0xFF;
                    int b = prev[i] & 0xFF;
                    int c = prev[i - bpp] & 0xFF;
                    int p = a + b - c;
                    int pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c);
                    cur[i] += (pa <= pb && pa <= pc) ? a : (pb <= pc ? b : c);
                }
                break;
            default:
                throw err("filtro PNG invalido: " + ft);
        }
    }

    private static int sample(byte[] row, int sampleIdx, int bitDepth) {
        switch (bitDepth) {
            case 8:
                return row[sampleIdx] & 0xFF;
            case 16:
                return row[sampleIdx * 2] & 0xFF;
            case 1:
            case 2:
            case 4: {
                int bitPos = sampleIdx * bitDepth;
                int byteIdx = bitPos >>> 3;
                int shift = 8 - bitDepth - (bitPos & 7);
                int mask = (1 << bitDepth) - 1;
                return (row[byteIdx] >> shift) & mask;
            }
            default:
                return 0;
        }
    }

    private static int channelsOf(int colorType) throws IOException {
        switch (colorType) {
            case 0: return 1;
            case 2: return 3;
            case 3: return 1;
            case 4: return 2;
            case 6: return 4;
            default: throw err("colorType invalido: " + colorType);
        }
    }

    private static int passW(int w, int p) {
        return (w - PXS[p] + PXSTEP[p] - 1) / PXSTEP[p];
    }

    private static int passH(int h, int p) {
        return (h - PYS[p] + PYSTEP[p] - 1) / PYSTEP[p];
    }

    private static int beInt(byte[] d, int p) {
        return ((d[p] & 0xFF) << 24) | ((d[p + 1] & 0xFF) << 16)
                | ((d[p + 2] & 0xFF) << 8) | (d[p + 3] & 0xFF);
    }

    private static int beShort(byte[] d, int p) {
        return ((d[p] & 0xFF) << 8) | (d[p + 1] & 0xFF);
    }

    private static IOException err(String msg) {
        return new IOException("PNG: " + msg);
    }
}
