package com.nokia.mid.ui;

import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;

/**
 * Nokia FullCanvas: canvas siempre en pantalla completa (sin barras de
 * título/softkeys). Los juegos que lo usan suelen pintar a pantalla completa.
 */
public class FullCanvas extends Canvas {

    public FullCanvas() {
        super();
        fullScreenMode = true;
    }

    @Override
    public void setFullScreenMode(boolean mode) {
        if (!mode) throw new IllegalArgumentException("FullCanvas always full screen");
    }

    @Override
    public boolean isFullScreenMode() {
        return true;
    }

    @Override
    protected void paint(Graphics g) {
    }
}
