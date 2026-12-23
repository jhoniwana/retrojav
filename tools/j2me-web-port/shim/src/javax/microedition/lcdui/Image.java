package javax.microedition.lcdui;

import collider.web.Canvas2D;
import collider.web.Png;
import collider.web.Res;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/**
 * Image MIDP: inmutable (PNG decodificado en Java, pixels ARGB + superficie
 * canvas) o mutable (superficie canvas sobre la que se dibuja con Graphics).
 */
public class Image {

    private int[] pixels;       // ARGB para inmutables; null para mutables
    private int surf;           // id de superficie canvas (JS)
    private JSObject canvasRef; // mantiene vivo el canvas mientras viva la Image
    private int w, h;
    private final boolean mutable;

    // ---- creación ----

    public static Image createImage(int width, int height) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException();
        Image img = new Image(true);
        img.w = width;
        img.h = height;
        img.surf = Canvas2D.createSurface(width, height);
        img.holdSurface();
        return img;
    }

    public static Image createImage(Image source, int x, int y, int width, int height, int transform) {
        if (source == null) throw new NullPointerException();
        if (width <= 0 || height <= 0) throw new IllegalArgumentException();
        if (x + width > source.w || y + height > source.h || x < 0 || y < 0)
            throw new IllegalArgumentException();
        if (transform < 0 || transform > 7) throw new IllegalArgumentException();
        boolean swap = (transform == 4 || transform == 5 || transform == 6 || transform == 7);
        int nw = swap ? height : width;
        int nh = swap ? width : height;
        Image img = new Image(false);
        img.w = nw;
        img.h = nh;
        if (source.pixels != null) {
            // transformación de pixels en Java (getRGB sigue funcionando)
            int[] src = source.pixels;
            int[] dst = new int[nw * nh];
            for (int dy = 0; dy < nh; dy++) {
                for (int dx = 0; dx < nw; dx++) {
                    int sx;
                    int sy;
                    switch (transform) {
                        case 0:  sx = x + dx;               sy = y + dy; break;
                        case 1:  sx = x + dx;               sy = y + height - 1 - dy; break;
                        case 2:  sx = x + width - 1 - dx;  sy = y + dy; break;
                        case 3:  sx = x + width - 1 - dx;  sy = y + height - 1 - dy; break;
                        case 4:  sx = x + dy;               sy = y + dx; break;
                        case 5:  sx = x + dy;               sy = y + height - 1 - dx; break;
                        case 6:  sx = x + width - 1 - dy;  sy = y + dx; break;
                        default: sx = x + width - 1 - dy;  sy = y + height - 1 - dx; break;
                    }
                    dst[dy * nw + dx] = src[sy * source.w + sx];
                }
            }
            img.pixels = dst;
            img.surf = Canvas2D.surfaceFromPixels(nw, nh, dst);
            img.holdSurface();
        } else {
            // fuente mutable: transformar en el lado canvas
            img.surf = regionSurf(source.surf, x, y, width, height, transform);
            img.holdSurface();
        }
        return img;
    }

    public static Image createImage(InputStream stream) throws IOException {
        if (stream == null) throw new IOException("stream nulo");
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = stream.read(buf)) > 0) bos.write(buf, 0, n);
            return createImage(bos.toByteArray(), 0, bos.size());
        } finally {
            try { stream.close(); } catch (IOException ignore) { }
        }
    }

    public static Image createImage(byte[] imageData, int imageOffset, int imageLength)
            throws IOException {
        if (imageData == null) throw new NullPointerException();
        if (imageOffset < 0 || imageOffset + imageLength > imageData.length)
            throw new ArrayIndexOutOfBoundsException();
        byte[] copy = new byte[imageLength];
        System.arraycopy(imageData, imageOffset, copy, 0, imageLength);
        int w = Png.widthOf(copy);
        int[] px;
        try {
            px = Png.decode(copy);
        } catch (IOException e) {
            throw new IOException("imagen no soportada: " + e.getMessage());
        }
        Image img = new Image(false);
        img.w = w;
        img.h = px.length / w;
        img.pixels = px;
        img.surf = Canvas2D.surfaceFromPixels(img.w, img.h, px);
        img.holdSurface();
        return img;
    }

    public static Image createImage(String name) throws IOException {
        if (name == null) throw new NullPointerException();
        byte[] data = Res.bytes(name);
        if (data == null) throw new IOException("recurso no encontrado: " + name);
        return createImage(data, 0, data.length);
    }

    public static Image createRGBImage(int[] rgb, int width, int height, boolean processAlpha) {
        if (rgb == null) throw new NullPointerException();
        if (width <= 0 || height <= 0) throw new IllegalArgumentException();
        int[] copy = new int[rgb.length];
        if (processAlpha) {
            System.arraycopy(rgb, 0, copy, 0, rgb.length);
        } else {
            for (int i = 0; i < rgb.length; i++) copy[i] = rgb[i] | 0xFF000000;
        }
        Image img = new Image(false);
        img.w = width;
        img.h = height;
        img.pixels = copy;
        img.surf = Canvas2D.surfaceFromPixels(width, height, copy);
        img.holdSurface();
        return img;
    }

    private Image(boolean mutable) {
        this.mutable = mutable;
    }

    private void holdSurface() {
        canvasRef = Canvas2D.surfaceHandle(surf);
    }

    // ---- API pública ----

    public Graphics getGraphics() {
        if (!mutable) throw new IllegalStateException("imagen inmutable");
        return new Graphics(surf, w, h);
    }

    public boolean isMutable() {
        return mutable;
    }

    public int getWidth() {
        return w;
    }

    public int getHeight() {
        return h;
    }

    public void getRGB(int[] rgbData, int offset, int scanlength, int x, int y,
                       int width, int height) {
        if (rgbData == null) throw new NullPointerException();
        if (pixels == null) {
            // imagen mutable: el juego no lo usa; devolver transparente
            for (int i = 0; i < rgbData.length; i++) rgbData[i] = 0;
            return;
        }
        for (int row = 0; row < height; row++) {
            int sy = y + row;
            if (sy < 0 || sy >= h) continue;
            int cols = Math.min(width, w - x);
            if (cols <= 0) break;
            System.arraycopy(pixels, sy * w + x, rgbData, offset + row * scanlength, cols);
        }
    }

    // ---- interno ----

    int surf() {
        // Lee canvasRef para que el optimizador no elimine la referencia fuerte.
        if (canvasRef == null) holdSurface();
        return surf;
    }

    int[] pixels() {
        return pixels;
    }

    void recreate(int nw, int nh) {
        // sólo interno (GameCanvas al cambiar tamaño/modo)
        if (surf > 0) Canvas2D.disposeSurface(surf);
        w = nw;
        h = nh;
        pixels = null;
        surf = Canvas2D.createSurface(nw, nh);
        holdSurface();
    }

    @JSBody(params = {"srcSurf", "x", "y", "w", "h", "transform"},
            script = "return C4DJ.surfaceFromRegion(srcSurf|0,x|0,y|0,w|0,h|0,transform|0);")
    private static native int regionSurf(int srcSurf, int x, int y, int w, int h, int transform);
}
