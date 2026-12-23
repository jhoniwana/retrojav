package com.nokia.mid.ui;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

/**
 * Implementación de DirectGraphics sobre el Graphics MIDP del shim.
 */
final class DirectGraphicsImpl implements DirectGraphics {

    private final Graphics g;

    DirectGraphicsImpl(Graphics g) {
        this.g = g;
    }

    private static int toTransform(int manipulation) {
        int rot = manipulation & 0x1FF;
        boolean flipH = (manipulation & FLIP_HORIZONTAL) != 0;
        boolean flipV = (manipulation & FLIP_VERTICAL) != 0;
        // MIDP transforms: 0 none, 2 mirror, 5 rot90, 3 rot180, 6 rot270,
        // 7 mirror_rot90, 1 mirror_rot180, 4 mirror_rot270
        if (!flipH && !flipV) {
            if (rot == ROTATE_90) return 5;
            if (rot == ROTATE_180) return 3;
            if (rot == ROTATE_270) return 6;
            return 0;
        }
        if (flipH && !flipV) {
            if (rot == ROTATE_90) return 7;
            if (rot == ROTATE_180) return 1;
            if (rot == ROTATE_270) return 4;
            return 2;
        }
        if (flipV && !flipH) {
            if (rot == ROTATE_90) return 4;
            if (rot == ROTATE_180) return 2;
            if (rot == ROTATE_270) return 7;
            return 1;
        }
        // both flips == 180 rotation before the additional rotation
        if (rot == ROTATE_90) return 6;
        if (rot == ROTATE_180) return 0;
        if (rot == ROTATE_270) return 5;
        return 3;
    }

    private static int addAlpha(int argbColor) {
        return argbColor;
    }

    public int getNativePixelFormat() {
        return TYPE_USHORT_565_RGB;
    }

    public int getAlphaComponent() {
        return 255;
    }

    public void setARGBColor(int argbColor) {
        g.setColor(argbColor & 0xFFFFFF);
    }

    public void drawImage(Image img, int x, int y, int anchor, int manipulation) {
        if (img == null) return;
        if (manipulation == 0) {
            g.drawImage(img, x, y, anchor);
            return;
        }
        int t = toTransform(manipulation);
        int hAnchor = anchor & (Graphics.LEFT | Graphics.RIGHT | Graphics.HCENTER);
        int vAnchor = anchor & (Graphics.TOP | Graphics.BOTTOM | Graphics.VCENTER);
        if (hAnchor == 0) hAnchor = Graphics.LEFT;
        if (vAnchor == 0) vAnchor = Graphics.TOP;
        int w = img.getWidth();
        int h = img.getHeight();
        int px = x;
        int py = y;
        if (hAnchor == Graphics.RIGHT) px -= w;
        else if (hAnchor == Graphics.HCENTER) px -= w / 2;
        if (vAnchor == Graphics.BOTTOM) py -= h;
        else if (vAnchor == Graphics.VCENTER) py -= h / 2;
        g.drawRegion(img, 0, 0, w, h, t, px, py, Graphics.LEFT | Graphics.TOP);
    }

    public void drawPixels(byte[] pixels, byte[] transparencyMask, int offset, int scanlength,
                           int x, int y, int width, int height, int manipulation, int format) {
        if (pixels == null || width <= 0 || height <= 0) return;
        int[] rgb = new int[width * height];
        for (int row = 0; row < height; row++) {
            for (int col = 0; col < width; col++) {
                int idx = offset + row * scanlength + col;
                if (idx < 0 || idx >= pixels.length) continue;
                int v = pixels[idx] & 0xFF;
                // 8-bit gray approximation; enough for games using masks
                boolean isTransparent = transparencyMask != null && idx < transparencyMask.length
                        && transparencyMask[idx] == 0;
                rgb[row * width + col] = isTransparent ? 0 : (0xFF000000 | (v << 16) | (v << 8) | v);
            }
        }
        drawRgb(rgb, width, height, x, y, manipulation);
    }

    public void drawPixels(int[] pixels, int offset, int scanlength,
                           int x, int y, int width, int height, int manipulation, int format) {
        if (pixels == null || width <= 0 || height <= 0) return;
        int[] rgb = new int[width * height];
        for (int row = 0; row < height; row++) {
            for (int col = 0; col < width; col++) {
                int idx = offset + row * scanlength + col;
                if (idx < 0 || idx >= pixels.length) continue;
                int p = pixels[idx];
                if (format == TYPE_INT_888_RGB) {
                    rgb[row * width + col] = 0xFF000000 | (p & 0xFFFFFF);
                } else {
                    rgb[row * width + col] = p;
                }
            }
        }
        drawRgb(rgb, width, height, x, y, manipulation);
    }

    public void drawPixels(short[] pixels, int offset, int scanlength,
                           int x, int y, int width, int height, int manipulation, int format) {
        if (pixels == null || width <= 0 || height <= 0) return;
        int[] rgb = new int[width * height];
        for (int row = 0; row < height; row++) {
            for (int col = 0; col < width; col++) {
                int idx = offset + row * scanlength + col;
                if (idx < 0 || idx >= pixels.length) continue;
                int p = pixels[idx] & 0xFFFF;
                int a = 0xFF, r, gg, b;
                if (format == TYPE_USHORT_4444_ARGB) {
                    a = ((p >> 12) & 0xF) * 17;
                    r = ((p >> 8) & 0xF) * 17;
                    gg = ((p >> 4) & 0xF) * 17;
                    b = (p & 0xF) * 17;
                } else if (format == TYPE_USHORT_1555_ARGB) {
                    a = ((p >> 15) & 1) == 0 ? 0xFF : 0;
                    r = ((p >> 10) & 0x1F) * 255 / 31;
                    gg = ((p >> 5) & 0x1F) * 255 / 31;
                    b = (p & 0x1F) * 255 / 31;
                } else if (format == TYPE_USHORT_444_RGB) {
                    r = ((p >> 8) & 0xF) * 17;
                    gg = ((p >> 4) & 0xF) * 17;
                    b = (p & 0xF) * 17;
                } else { // 565
                    r = ((p >> 11) & 0x1F) * 255 / 31;
                    gg = ((p >> 5) & 0x3F) * 255 / 63;
                    b = (p & 0x1F) * 255 / 31;
                }
                rgb[row * width + col] = (a << 24) | (r << 16) | (gg << 8) | b;
            }
        }
        drawRgb(rgb, width, height, x, y, manipulation);
    }

    public void drawPixels(short[] pixels, boolean transparency, int offset, int scanlength,
                           int x, int y, int width, int height, int manipulation, int format) {
        drawPixels(pixels, offset, scanlength, x, y, width, height, manipulation, format);
    }

    public void drawPixels(int[] pixels, boolean transparency, int offset, int scanlength,
                           int x, int y, int width, int height, int manipulation, int format) {
        drawPixels(pixels, offset, scanlength, x, y, width, height, manipulation, format);
    }

    public void drawPixels(byte[] pixels, boolean transparency, int offset, int scanlength,
                           int x, int y, int width, int height, int manipulation, int format) {
        if (pixels == null || width <= 0 || height <= 0) return;
        int[] rgb = new int[width * height];
        for (int row = 0; row < height; row++) {
            for (int col = 0; col < width; col++) {
                int idx = offset + row * scanlength + col;
                if (idx < 0 || idx >= pixels.length) continue;
                int v = pixels[idx] & 0xFF;
                if (format == TYPE_BYTE_332_RGB) {
                    int r = ((v >> 5) & 7) * 255 / 7;
                    int gg = ((v >> 2) & 7) * 255 / 7;
                    int b = (v & 3) * 255 / 3;
                    rgb[row * width + col] = 0xFF000000 | (r << 16) | (gg << 8) | b;
                } else {
                    rgb[row * width + col] = 0xFF000000 | (v << 16) | (v << 8) | v;
                }
            }
        }
        drawRgb(rgb, width, height, x, y, manipulation);
    }

    private void drawRgb(int[] rgb, int w, int h, int x, int y, int manipulation) {
        Image img = Image.createRGBImage(rgb, w, h, true);
        drawImage(img, x, y, Graphics.LEFT | Graphics.TOP, manipulation);
    }

    public void getPixels(short[] pixels, int offset, int scanlength,
                          int x, int y, int width, int height, int format) {
        if (pixels == null) return;
        for (int i = 0; i < pixels.length; i++) pixels[i] = 0;
    }

    public void getPixels(int[] pixels, int offset, int scanlength,
                          int x, int y, int width, int height, int format) {
        if (pixels == null) return;
        for (int i = 0; i < pixels.length; i++) pixels[i] = 0;
    }

    public void fillPolygon(int[] xPoints, int xOffset, int[] yPoints, int yOffset,
                            int nPoints, int argbColor) {
        if (nPoints < 3) return;
        setARGBColor(argbColor);
        for (int i = 1; i < nPoints - 1; i++) {
            int x1 = xPoints[xOffset], y1 = yPoints[yOffset];
            int x2 = xPoints[xOffset + i], y2 = yPoints[yOffset + i];
            int x3 = xPoints[xOffset + i + 1], y3 = yPoints[yOffset + i + 1];
            g.fillTriangle(x1, y1, x2, y2, x3, y3);
        }
    }

    public void drawPolygon(int[] xPoints, int xOffset, int[] yPoints, int yOffset,
                            int nPoints, int argbColor) {
        if (nPoints < 2) return;
        setARGBColor(argbColor);
        for (int i = 0; i < nPoints; i++) {
            int j = (i + 1) % nPoints;
            g.drawLine(xPoints[xOffset + i], yPoints[yOffset + i],
                    xPoints[xOffset + j], yPoints[yOffset + j]);
        }
    }

    public void fillTriangle(int x1, int y1, int x2, int y2, int x3, int y3, int argbColor) {
        setARGBColor(argbColor);
        g.fillTriangle(x1, y1, x2, y2, x3, y3);
    }

    public void drawArc(int x, int y, int width, int height, int startAngle, int arcAngle, int argbColor) {
        setARGBColor(argbColor);
        g.drawArc(x, y, width, height, startAngle, arcAngle);
    }

    public void drawLine(int x1, int y1, int x2, int y2, int argbColor) {
        setARGBColor(argbColor);
        g.drawLine(x1, y1, x2, y2);
    }

    public void drawRect(int x, int y, int width, int height, int argbColor) {
        setARGBColor(argbColor);
        g.drawRect(x, y, width, height);
    }

    public void fillRect(int x, int y, int width, int height, int argbColor) {
        setARGBColor(argbColor);
        g.fillRect(x, y, width, height);
    }

    public void drawText(String text, int x, int y, int anchor, int manipulation) {
        g.drawString(text, x, y, anchor);
    }

    public int getRotation() {
        return 0;
    }
}
