package javax.microedition.lcdui;

import collider.web.Canvas2D;
import collider.web.EventPump;
import javax.microedition.lcdui.game.GameCanvas;
import javax.microedition.midlet.MIDlet;

/**
 * Display MIDP: pantalla única del tamaño configurado (Cfg; normalmente
 * 240x320 o 320x240). El buffer es una superficie canvas que el glue JS
 * presenta en la página.
 */
public final class Display {

    public static final int SCREEN_WIDTH = parseInt(collider.web.Cfg.getScreenWidth(), 240);
    public static final int SCREEN_HEIGHT = parseInt(collider.web.Cfg.getScreenHeight(), 320);

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return def; }
    }
    public static final int CHROME_TITLE_H = 18;
    public static final int CHROME_SOFT_H = 22;

    static final int SCREEN_SURF = Canvas2D.createSurface(SCREEN_WIDTH, SCREEN_HEIGHT);

    static {
        Canvas2D.markScreen(SCREEN_SURF);
    }

    private static Display primary;

    // ---- estado ----
    private Displayable current;
    private Displayable pendingAfterAlert;
    private boolean dirty = false;
    private final Object renderLock = new Object();

    private Display() {
    }

    public static Display getDisplay(MIDlet m) {
        if (m == null) throw new NullPointerException();
        synchronized (Display.class) {
            if (primary == null) primary = new Display();
            return primary;
        }
    }

    public Displayable getCurrent() {
        synchronized (this) {
            return current;
        }
    }

    public void setCurrent(Displayable next) {
        Displayable prev;
        synchronized (this) {
            prev = current;
            current = next;
            if (!(next instanceof Alert)) pendingAfterAlert = null;
        }
        if (prev != null && prev != next) {
            prev.notifyHidden();
        }
        if (next != null) {
            next.notifyShown();
            if (next instanceof Alert) {
                ((Alert) next).arm(this);
            }
        }
        refresh();
    }

    public void setCurrent(Alert alert, Displayable next) {
        synchronized (this) {
            this.pendingAfterAlert = next;
        }
        setCurrent(alert);
    }

    public void setCurrentItem(Item item) {
        // no soportado (no lo usa el juego)
    }

    public boolean isCurrent(Displayable d) {
        return getCurrent() == d;
    }

    static boolean isScreenVisible() {
        return ScreenBridge.visible;
    }

    /** Llamado por el port cuando la pestaña se muestra/oculta. */
    public static void notifyVisibility(boolean visible) {
        ScreenBridge.setVisible(visible);
        Display d = primary();
        if (d != null) {
            Displayable cur = d.getCurrent();
            if (cur != null) {
                if (visible) cur.notifyShown();
                else cur.notifyHidden();
            }
        }
    }

    // ---- render ----

    /** Marca la pantalla como sucia (el bucle de 60 Hz la repinta). */
    public static void refresh() {
        Display d = primary();
        if (d == null) return;
        d.dirty = true;
    }

    static void serviceRepaintsNow() {
        renderNow();
    }

    /** MIDP Display.callSerially: ejecuta la tarea en el hilo de eventos. */
    public void callSerially(Runnable r) {
        if (r != null) EventPump.INSTANCE.post(r);
    }

    public boolean flashBacklight(int duration) {
        return false;
    }

    public boolean isColor() {
        return true;
    }

    public int numColors() {
        return 65536;
    }

    public int getColorCount() {
        return 65536;
    }

    public int getNumAlphaLevels() {
        return 256;
    }

    public int numAlphaLevels() {
        return 256;
    }

    /** Vibración del teléfono (si el navegador la soporta). */
    public boolean vibrate(int duration) {
        try {
            return vibrateJs(duration);
        } catch (Throwable t) {
            return false;
        }
    }

    @org.teavm.jso.JSBody(params = {"ms"}, script =
        "try { if (navigator.vibrate) { return navigator.vibrate(ms|0); } } catch (e) {} return false;")
    private static native boolean vibrateJs(int ms);

    public static void renderNow() {
        Display d = primary();
        if (d == null) return;
        synchronized (d.renderLock) {
            d.doRender();
        }
    }

    /** Render sólo si hay cambios (lo llama el bucle de 60 Hz del glue). */
    public static void renderIfDirty() {
        Display d = primary();
        if (d == null) return;
        if (d.dirty || d.current == null) {
            synchronized (d.renderLock) {
                d.doRender();
            }
            d.dirty = false;
        }
    }

    private void doRender() {
        Displayable cur = current;
        if (cur == null) {
            Canvas2D.fillRect(SCREEN_SURF, 0, 0, SCREEN_WIDTH, SCREEN_HEIGHT, 0x000000,
                    0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
            return;
        }
        cur.renderTo(SCREEN_SURF);
        dirty = false;
    }

    void dismissAlert(Alert a) {
        Displayable next;
        synchronized (this) {
            next = (current == a) ? pendingAfterAlert : current;
            pendingAfterAlert = null;
        }
        if (next == null) next = current;
        setCurrent(next);
    }

    // ---- helpers de render con "chrome" (barras título/softkeys) ----

    public static void blitContentWithChrome(int screen, Canvas c, Image content) {
        if (c.isFullScreenMode()) {
            Canvas2D.drawImage(screen, 0, 0, SCREEN_WIDTH, SCREEN_HEIGHT, content.surf(), 0, 0);
        } else {
            drawChrome(screen, c, content);
        }
    }

    /** Dibuja barra de título + contenido + barra de softkeys. */
    static void drawChrome(int screen, Displayable d, Image content) {
        int w = SCREEN_WIDTH;
        Graphics g = new Graphics(screen, SCREEN_WIDTH, SCREEN_HEIGHT);
        g.setColor(0x000000);
        g.fillRect(0, 0, w, SCREEN_HEIGHT);
        // barra de título
        g.setColor(0x0055AA);
        g.fillRect(0, 0, w, CHROME_TITLE_H);
        g.setColor(0xFFFFFF);
        Font titleFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        g.setFont(titleFont);
        String title = d.getTitle();
        if (title == null) title = "";
        g.drawString(clipText(titleFont, title, w - 8), 4, 12,
                Graphics.LEFT | Graphics.BASELINE);
        // contenido
        if (content != null) {
            Canvas2D.drawImage(screen, 0, CHROME_TITLE_H, w,
                    SCREEN_HEIGHT - CHROME_TITLE_H, content.surf(), 0, CHROME_TITLE_H);
        }
        drawChromeSoftBarOnly(screen, d);
    }

    /** Sólo la barra inferior de softkeys. */
    static void drawChromeSoftBarOnly(int screen, Displayable d) {
        int w = SCREEN_WIDTH;
        int softY = SCREEN_HEIGHT - CHROME_SOFT_H;
        Graphics g = new Graphics(screen, SCREEN_WIDTH, SCREEN_HEIGHT);
        g.setColor(0x333333);
        g.fillRect(0, softY, w, CHROME_SOFT_H);
        g.setColor(0xFFFFFF);
        Font f = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        g.setFont(f);
        java.util.List<Command> cmds = d.commandList();
        // prioridad menor = más importante
        cmds.sort((a, b) -> Integer.compare(a.getPriority(), b.getPriority()));
        Command left = null, right = null;
        if (!cmds.isEmpty()) left = cmds.get(0);
        if (cmds.size() > 1) right = cmds.get(1);
        if (left != null) {
            g.drawString(clipText(f, left.getLabel(), w / 2 - 10), 4, softY + 14, Graphics.LEFT | Graphics.BASELINE);
        }
        if (right != null) {
            String s = clipText(f, right.getLabel(), w / 2 - 10);
            int sw = f.stringWidth(s);
            g.drawString(s, w - sw - 4, softY + 14, Graphics.LEFT | Graphics.BASELINE);
        }
    }

    private static String clipText(Font f, String s, int maxW) {
        if (s == null) return "";
        while (s.length() > 1 && f.stringWidth(s) > maxW) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    // ---- eventos hacia la bomba ----

    static void postToPump(Runnable r) {
        EventPump.INSTANCE.post(r);
    }

    /** Entrega una tecla al canvas/form actual (la llama el glue JS). */
    public static void deliverKey(int keyCode, boolean pressed) {
        Display d = primary();
        if (d == null) return;
        postToPump(() -> {
            Displayable cur = d.getCurrent();
            if (cur instanceof Screen) {
                ((Screen) cur).handleKey(keyCode, pressed);
                return;
            }
            if (cur instanceof Canvas) {
                Canvas c = (Canvas) cur;
                c.updateKeyState(keyCode, pressed);
                if (c instanceof GameCanvas && ((GameCanvas) c).suppressesKeyEvents()) return;
                if (pressed) c.keyPressed(keyCode);
                else c.keyReleased(keyCode);
            }
        });
    }

    public static void deliverKeyRepeated(int keyCode) {
        Display d = primary();
        if (d == null) return;
        postToPump(() -> {
            Displayable cur = d.getCurrent();
            if (cur instanceof Screen) {
                ((Screen) cur).handleKey(keyCode, true);
            } else if (cur instanceof Canvas) {
                Canvas c = (Canvas) cur;
                if (!(c instanceof GameCanvas && ((GameCanvas) c).suppressesKeyEvents())) {
                    c.keyRepeated(keyCode);
                }
            }
        });
    }

    /** Texto tecleado (para Form/TextField). */
    public static void deliverTypedChar(char ch) {
        Display d = primary();
        if (d == null) return;
        postToPump(() -> {
            Displayable cur = d.getCurrent();
            if (cur instanceof Screen) ((Screen) cur).handleTypedChar(ch);
        });
    }

    public static void deliverPointer(int x, int y, int kind) {
        Display d = primary();
        if (d == null) return;
        postToPump(() -> {
            Displayable cur = d.getCurrent();
            if (cur instanceof Canvas) {
                Canvas c = (Canvas) cur;
                if (kind == 0) c.pointerPressed(x, y);
                else if (kind == 1) c.pointerDragged(x, y);
                else c.pointerReleased(x, y);
            }
        });
    }

    static Display primary() {
        synchronized (Display.class) {
            return primary;
        }
    }

    // ---- puente de visibilidad (lo controla el glue JS) ----
    static final class ScreenBridge {
        static volatile boolean visible = true;

        static void setVisible(boolean v) {
            visible = v;
        }
    }
}
