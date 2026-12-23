package com.nokia.mid.ui;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

/**
 * Nokia UI DirectUtils.
 */
public final class DirectUtils {

    private DirectUtils() {
    }

    public static DirectGraphics getDirectGraphics(Graphics g) {
        if (g == null) return null;
        return new DirectGraphicsImpl(g);
    }

    public static Image createImage(byte[] imageData, int imageOffset, int imageLength) {
        try {
            return Image.createImage(imageData, imageOffset, imageLength);
        } catch (Exception e) {
            return null;
        }
    }

    public static Image createImage(int width, int height) {
        return Image.createImage(width, height);
    }
}
