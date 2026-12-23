package javax.microedition.lcdui;

import collider.web.Canvas2D;

/**
 * Graphics MIDP sobre superficies canvas 2D (puente C4DJ). El clip se
 * guarda en coordenadas de dispositivo: translate() no lo mueve; setClip y
 * clipRect reciben coordenadas relativas al origen actual y getClip* las
 * devuelven relativas a ese mismo origen. Operaciones stateless: cada
 * llamada lleva clip/color/fuente al puente Canvas2D.
 */
public class Graphics {

    public static final int HCENTER = 1;
    public static final int VCENTER = 2;
    public static final int LEFT = 4;
    public static final int RIGHT = 8;
    public static final int TOP = 16;
    public static final int BOTTOM = 32;
    public static final int BASELINE = 64;

    public static final int SOLID = 0;
    public static final int DOTTED = 1;

    private final int surf;
    private final int width, height;

    private int transX, transY;
    private int clr = 0x000000;
    private Font font = Font.getDefaultFont();
    private int strokeStyle = SOLID;
    // Clip en coordenadas de DISPOSITIVO (píxeles). MIDP: translate() no
    // modifica el clip; setClip/clipRect reciben coordenadas relativas al
    // origen actual y getClip* las devuelve relativas a ese mismo origen.
    private int clipX, clipY, clipW, clipH;

    Graphics(int surf, int w, int h) {
        this.surf = surf;
        this.width = w;
        this.height = h;
        this.clipX = 0;
        this.clipY = 0;
        this.clipW = w;
        this.clipH = h;
    }

    // ---- coordenadas / clip ----

    public void translate(int x, int y) {
        transX += x;
        transY += y;
    }

    public int getTranslateX() {
        return transX;
    }

    public int getTranslateY() {
        return transY;
    }

    public int getClipX() {
        return clipX - transX;
    }

    public int getClipY() {
        return clipY - transY;
    }

    public int getClipWidth() {
        return clipW;
    }

    public int getClipHeight() {
        return clipH;
    }

    public void clipRect(int x, int y, int cw, int ch) {
        int nx = x + transX;
        int ny = y + transY;
        int nx1 = Math.max(clipX, nx);
        int ny1 = Math.max(clipY, ny);
        int nx2 = Math.min(clipX + clipW, nx + Math.max(0, cw));
        int ny2 = Math.min(clipY + clipH, ny + Math.max(0, ch));
        if (cw <= 0 || ch <= 0) { nx2 = nx1; ny2 = ny1; }
        if (nx2 < nx1) nx2 = nx1;
        if (ny2 < ny1) ny2 = ny1;
        clipX = nx1;
        clipY = ny1;
        clipW = nx2 - nx1;
        clipH = ny2 - ny1;
    }

    public void setClip(int x, int y, int cw, int ch) {
        int nx = x + transX;
        int ny = y + transY;
        int w = Math.max(0, cw);
        int h = Math.max(0, ch);
        int x1 = Math.max(0, nx);
        int y1 = Math.max(0, ny);
        int x2 = Math.min(width, nx + w);
        int y2 = Math.min(height, ny + h);
        if (x2 < x1) x2 = x1;
        if (y2 < y1) y2 = y1;
        clipX = x1;
        clipY = y1;
        clipW = x2 - x1;
        clipH = y2 - y1;
    }

    private int ax() {
        return clipX;
    }

    private int ay() {
        return clipY;
    }

    // ---- color ----

    public void setColor(int RGB) {
        clr = RGB & 0xFFFFFF;
    }

    public void setColor(int red, int green, int blue) {
        if ((red | green | blue) < 0 || red > 255 || green > 255 || blue > 255)
            throw new IllegalArgumentException("RGB fuera de rango");
        clr = (red << 16) | (green << 8) | blue;
    }

    public void setGrayScale(int value) {
        int v = Math.max(0, Math.min(255, value));
        clr = (v << 16) | (v << 8) | v;
    }

    public int getGrayScale() {
        return clr & 0xFF;
    }

    public int getColor() {
        return clr;
    }

    public int getRed() {
        return (clr >> 16) & 0xFF;
    }

    public int getGreen() {
        return (clr >> 8) & 0xFF;
    }

    public int getBlue() {
        return clr & 0xFF;
    }

    public int getDisplayColor(int color) {
        return color;
    }

    // ---- fuente / trazo ----

    public void setFont(Font font) {
        this.font = font == null ? Font.getDefaultFont() : font;
    }

    public Font getFont() {
        return font;
    }

    public void setStrokeStyle(int style) {
        if (style != SOLID && style != DOTTED) throw new IllegalArgumentException();
        this.strokeStyle = style;
    }

    public int getStrokeStyle() {
        return strokeStyle;
    }

    private boolean dotted() {
        return strokeStyle == DOTTED;
    }

    // ---- primitivas ----

    public void drawLine(int x1, int y1, int x2, int y2) {
        Canvas2D.drawLine(surf, ax(), ay(), clipW, clipH, clr, dotted(),
                transX + x1, transY + y1, transX + x2, transY + y2);
    }

    public void drawRect(int x, int y, int w, int h) {
        Canvas2D.drawRect(surf, ax(), ay(), clipW, clipH, clr, dotted(),
                transX + x, transY + y, w, h);
    }

    public void fillRect(int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        Canvas2D.fillRect(surf, ax(), ay(), clipW, clipH, clr,
                transX + x, transY + y, w, h);
    }

    public void drawRoundRect(int x, int y, int w, int h, int arcWidth, int arcHeight) {
        Canvas2D.drawRoundRect(surf, ax(), ay(), clipW, clipH, clr, dotted(),
                transX + x, transY + y, Math.max(0, w), Math.max(0, h), arcWidth, arcHeight);
    }

    public void fillRoundRect(int x, int y, int w, int h, int arcWidth, int arcHeight) {
        if (w <= 0 || h <= 0) return;
        Canvas2D.fillRoundRect(surf, ax(), ay(), clipW, clipH, clr,
                transX + x, transY + y, w, h, arcWidth, arcHeight);
    }

    public void drawArc(int x, int y, int w, int h, int startAngle, int arcAngle) {
        Canvas2D.drawArc(surf, ax(), ay(), clipW, clipH, clr, dotted(),
                transX + x, transY + y, Math.max(0, w - 1), Math.max(0, h - 1),
                startAngle, arcAngle);
    }

    public void fillArc(int x, int y, int w, int h, int startAngle, int arcAngle) {
        if (w <= 0 || h <= 0) return;
        Canvas2D.fillArc(surf, ax(), ay(), clipW, clipH, clr,
                transX + x, transY + y, w, h, startAngle, arcAngle);
    }

    public void fillTriangle(int x1, int y1, int x2, int y2, int x3, int y3) {
        Canvas2D.fillTriangle(surf, ax(), ay(), clipW, clipH, clr,
                transX + x1, transY + y1, transX + x2, transY + y2,
                transX + x3, transY + y3);
    }

    // ---- texto ----

    public void drawString(String str, int x, int y, int anchor) {
        if (str == null) throw new NullPointerException();
        drawSubstringImpl(str, 0, str.length(), x, y, anchor);
    }

    public void drawSubstring(String str, int offset, int len, int x, int y, int anchor) {
        if (str == null) throw new NullPointerException();
        if (offset < 0 || offset > str.length() || len < 0 || offset + len > str.length())
            throw new StringIndexOutOfBoundsException();
        drawSubstringImpl(str, offset, len, x, y, anchor);
    }

    public void drawChar(char character, int x, int y, int anchor) {
        drawString(String.valueOf(character), x, y, anchor);
    }

    public void drawChars(char[] data, int offset, int len, int x, int y, int anchor) {
        if (data == null) throw new NullPointerException();
        drawString(new String(data, offset, len), x, y, anchor);
    }

    private void drawSubstringImpl(String str, int off, int len, int x, int y, int anchor) {
        int hAnchor = anchor & (LEFT | RIGHT | HCENTER);
        int vAnchor = anchor & (TOP | BOTTOM | BASELINE | VCENTER);
        if (hAnchor == 0) hAnchor = LEFT;
        if (vAnchor == 0) vAnchor = BASELINE;
        String s = str.substring(off, off + len);
        int sw = font.stringWidth(s);
        int px = transX + x;
        if (hAnchor == RIGHT) px -= sw;
        else if (hAnchor == HCENTER) px -= sw / 2;
        int py = transY + y;
        int baseline;
        switch (vAnchor) {
            case TOP:
                baseline = 1;
                break;
            case BOTTOM:
                baseline = 2;
                break;
            case VCENTER:
                baseline = 3;
                break;
            default:
                baseline = 0;
                break;
        }
        Canvas2D.drawString(surf, ax(), ay(), clipW, clipH, clr, font.css(), s, px, py, baseline);
        if (font.isUnderlined()) {
            int baseY = py;
            if (baseline == 1) baseY += font.getBaselinePosition();
            else if (baseline == 2) baseY -= font.getHeight() - font.getBaselinePosition();
            else if (baseline == 3) baseY += font.getBaselinePosition() - font.getHeight() / 2;
            Canvas2D.drawLine(surf, ax(), ay(), clipW, clipH, clr, false,
                    px, baseY + 1, px + sw, baseY + 1);
        }
    }

    // ---- imágenes ----

    public void drawImage(Image img, int x, int y, int anchor) {
        if (img == null) throw new NullPointerException();
        int w = img.getWidth();
        int h = img.getHeight();
        int hAnchor = anchor & (LEFT | RIGHT | HCENTER);
        int vAnchor = anchor & (TOP | BOTTOM | VCENTER);
        if (hAnchor == 0) hAnchor = LEFT;
        if (vAnchor == 0) vAnchor = TOP;
        int px = transX + x;
        int py = transY + y;
        if (hAnchor == RIGHT) px -= w;
        else if (hAnchor == HCENTER) px -= w / 2;
        if (vAnchor == BOTTOM) py -= h;
        else if (vAnchor == VCENTER) py -= h / 2;
        Canvas2D.drawImage(surf, ax(), ay(), clipW, clipH, img.surf(), px, py);
    }

    public void drawRegion(Image src, int x_src, int y_src, int width, int height,
                           int transform, int x_dest, int y_dest, int anchor) {
        if (src == null) throw new NullPointerException();
        if (width <= 0 || height <= 0) throw new IllegalArgumentException();
        if (transform < 0 || transform > 7) throw new IllegalArgumentException();
        if (x_src < 0 || y_src < 0 || x_src + width > src.getWidth()
                || y_src + height > src.getHeight()) {
            throw new IllegalArgumentException();
        }
        boolean swap = (transform == 4 || transform == 5 || transform == 6 || transform == 7);
        int w = swap ? height : width;
        int h = swap ? width : height;
        int hAnchor = anchor & (LEFT | RIGHT | HCENTER);
        int vAnchor = anchor & (TOP | BOTTOM | VCENTER);
        if (hAnchor == 0) hAnchor = LEFT;
        if (vAnchor == 0) vAnchor = TOP;
        int px = transX + x_dest;
        int py = transY + y_dest;
        if (hAnchor == RIGHT) px -= w;
        else if (hAnchor == HCENTER) px -= w / 2;
        if (vAnchor == BOTTOM) py -= h;
        else if (vAnchor == VCENTER) py -= h / 2;
        Canvas2D.drawRegion(surf, ax(), ay(), clipW, clipH, src.surf(),
                x_src, y_src, width, height, transform, px, py);
    }

    public void drawRGB(int[] rgbData, int offset, int scanlength, int x, int y,
                        int width, int height, boolean processAlpha) {
        if (rgbData == null) throw new NullPointerException();
        if (width <= 0 || height <= 0) return;
        Canvas2D.drawRGB(surf, ax(), ay(), clipW, clipH, rgbData, offset, scanlength,
                transX + x, transY + y, width, height, processAlpha);
    }

    public void copyArea(int x_src, int y_src, int width, int height,
                         int x_dest, int y_dest, int anchor) {
        // MIDP: las coordenadas de copyArea ignoran la traslación.
        if (width <= 0 || height <= 0) return;
        int hAnchor = anchor & (LEFT | RIGHT | HCENTER);
        int vAnchor = anchor & (TOP | BOTTOM | VCENTER);
        if (hAnchor == 0) hAnchor = LEFT;
        if (vAnchor == 0) vAnchor = TOP;
        int px = x_dest;
        int py = y_dest;
        if (hAnchor == RIGHT) px -= width;
        else if (hAnchor == HCENTER) px -= width / 2;
        if (vAnchor == BOTTOM) py -= height;
        else if (vAnchor == VCENTER) py -= height / 2;
        Canvas2D.copyArea(surf, x_src, y_src, width, height, px, py);
    }

    /** @deprecated interno: reinicia traslación y clip (frame nuevo). */
    void resetForFrame() {
        transX = 0;
        transY = 0;
        clipX = 0;
        clipY = 0;
        clipW = width;
        clipH = height;
    }
}
