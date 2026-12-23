package javax.microedition.lcdui.game;

import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

/**
 * GameCanvas con buffer fuera de pantalla y flushGraphics().
 */
public abstract class GameCanvas extends Canvas {

    private Image buffer;
    private final boolean suppressKeyEvents;

    protected GameCanvas(boolean suppressKeyEvents) {
        super();
        this.suppressKeyEvents = suppressKeyEvents;
        createBuffer();
    }

    private void createBuffer() {
        int w = Math.max(1, getWidth());
        int h = Math.max(1, getHeight());
        buffer = Image.createImage(w, h);
        // limpiar el buffer nuevo a negro
        Graphics g = buffer.getGraphics();
        g.setColor(0x000000);
        g.fillRect(0, 0, w, h);
    }

    protected Graphics getGraphics() {
        int w = getWidth();
        int h = getHeight();
        if (buffer == null || buffer.getWidth() != w || buffer.getHeight() != h) {
            createBuffer();
        }
        return buffer.getGraphics();
    }

    /** Publica el buffer en pantalla (asíncrono, como los teléfonos). */
    public void flushGraphics() {
        Display.refresh();
    }

    public void flushGraphics(int x, int y, int width, int height) {
        Display.refresh();
    }

    /** Estado de teclas para el modo suprimido. */
    @Override
    public int getKeyStates() {
        return super.getKeyStates();
    }

    public boolean suppressesKeyEvents() {
        return suppressKeyEvents;
    }

    @Override
    public void setFullScreenMode(boolean mode) {
        if (this.fullScreenMode == mode) return;
        this.fullScreenMode = mode;
        createBuffer();
        onSizeChanged(getWidth(), getHeight());
    }

    @Override
    protected void renderTo(int screenSurf) {
        if (buffer == null) createBuffer();
        Display.blitContentWithChrome(screenSurf, this, buffer);
    }
}
