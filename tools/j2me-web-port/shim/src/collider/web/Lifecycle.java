package collider.web;

/**
 * Ciclo de vida del port web: cierre del midlet y aviso al navegador.
 */
public final class Lifecycle {

    private static final Object LOCK = new Object();
    private static boolean destroyed = false;

    private Lifecycle() {
    }

    public static void onMidletDestroyed() {
        synchronized (LOCK) {
            destroyed = true;
            LOCK.notifyAll();
        }
        try {
            Canvas2D.gameExit();
        } catch (Throwable ignore) {
        }
    }

    public static boolean isDestroyed() {
        return destroyed;
    }

    /** Bloquea el hilo principal hasta el cierre del midlet. */
    public static void waitForDestroy(long timeoutMs) {
        synchronized (LOCK) {
            if (destroyed) return;
            try {
                LOCK.wait(timeoutMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
