package com.nokia.mid.ui;

import javax.microedition.lcdui.Image;

/**
 * Nokia UI DirectGraphics: dibujo directo con transformaciones y ARGB.
 */
public interface DirectGraphics {
    int FLIP_HORIZONTAL = 0x2000;
    int FLIP_VERTICAL = 0x4000;
    int ROTATE_90 = 0x5A;
    int ROTATE_180 = 0xB4;
    int ROTATE_270 = 0x10E;

    int TYPE_BYTE_1_GRAY = 1;
    int TYPE_BYTE_1_GRAY_VERTICAL = -1;
    int TYPE_BYTE_2_GRAY = 2;
    int TYPE_BYTE_4_GRAY = 4;
    int TYPE_BYTE_8_GRAY = 8;
    int TYPE_BYTE_332_RGB = 332;
    int TYPE_USHORT_4444_ARGB = 4444;
    int TYPE_USHORT_444_RGB = 444;
    int TYPE_USHORT_1555_ARGB = 1555;
    int TYPE_USHORT_565_RGB = 565;
    int TYPE_INT_888_RGB = 888;
    int TYPE_INT_8888_ARGB = 8888;

    int getNativePixelFormat();

    int getAlphaComponent();

    void setARGBColor(int argbColor);

    void drawImage(Image img, int x, int y, int anchor, int manipulation);

    void drawPixels(byte[] pixels, byte[] transparencyMask, int offset, int scanlength,
                    int x, int y, int width, int height, int manipulation, int format);

    void drawPixels(int[] pixels, int offset, int scanlength,
                    int x, int y, int width, int height, int manipulation, int format);

    void drawPixels(short[] pixels, int offset, int scanlength,
                    int x, int y, int width, int height, int manipulation, int format);

    void drawPixels(short[] pixels, boolean transparency, int offset, int scanlength,
                    int x, int y, int width, int height, int manipulation, int format);

    void drawPixels(int[] pixels, boolean transparency, int offset, int scanlength,
                    int x, int y, int width, int height, int manipulation, int format);

    void drawPixels(byte[] pixels, boolean transparency, int offset, int scanlength,
                    int x, int y, int width, int height, int manipulation, int format);

    void getPixels(short[] pixels, int offset, int scanlength,
                   int x, int y, int width, int height, int format);

    void getPixels(int[] pixels, int offset, int scanlength,
                   int x, int y, int width, int height, int format);

    void fillPolygon(int[] xPoints, int xOffset, int[] yPoints, int yOffset,
                     int nPoints, int argbColor);

    void drawPolygon(int[] xPoints, int xOffset, int[] yPoints, int yOffset,
                     int nPoints, int argbColor);

    void fillTriangle(int x1, int y1, int x2, int y2, int x3, int y3, int argbColor);

    void drawArc(int x, int y, int width, int height, int startAngle, int arcAngle, int argbColor);

    void drawLine(int x1, int y1, int x2, int y2, int argbColor);

    void drawRect(int x, int y, int width, int height, int argbColor);

    void fillRect(int x, int y, int width, int height, int argbColor);

    void drawText(String text, int x, int y, int anchor, int manipulation);

    int getRotation();
}
