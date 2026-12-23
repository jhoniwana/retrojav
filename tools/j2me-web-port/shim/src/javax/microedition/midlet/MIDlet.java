package javax.microedition.midlet;

import javax.microedition.lcdui.Display;

/**
 * MIDlet MIDP 2.0 sobre el runtime web (TeaVM).
 */
public abstract class MIDlet {

    private boolean destroyed = false;
    private boolean paused = false;

    protected MIDlet() {
    }

    protected abstract void startApp() throws javax.microedition.midlet.MIDletStateChangeException;

    protected abstract void pauseApp();

    protected abstract void destroyApp(boolean unconditional)
            throws javax.microedition.midlet.MIDletStateChangeException;

    public final String getAppProperty(String key) {
        return collider.web.Cfg.getAppProperty(key);
    }

    public final int checkPermission(String permission) {
        return 0;
    }

    /** Petición de URL externa (el juego la usa para enlaces; se ignora). */
    public final boolean platformRequest(String url) {
        try {
            collider.web.Canvas2D.log("platformRequest ignorado: " + url);
        } catch (Throwable ignore) {
        }
        return false;
    }

    /** Solicita terminar el midlet. */
    public final void notifyDestroyed() {
        if (destroyed) return;
        destroyed = true;
        try {
            Display.notifyVisibility(false);
        } catch (Throwable ignore) {
        }
        collider.web.Lifecycle.onMidletDestroyed();
    }

    public final void notifyPaused() {
        paused = true;
    }

    public final void resumeRequest() {
        paused = false;
    }

    public final boolean isPaused() {
        return paused;
    }

    // ---- interno del port ----

    public void portStartApp() throws MIDletStateChangeException {
        startApp();
    }

    public void portPauseApp() {
        pauseApp();
    }

    public void portDestroyApp(boolean unconditional) throws MIDletStateChangeException {
        destroyApp(unconditional);
    }
}
