package collider.web;

import java.util.ArrayList;
import java.util.List;

/**
 * Bomba de eventos estilo "hilo de eventos del teléfono": todos los
 * callbacks que el juego recibe (teclas, show/hideNotify, commandAction,
 * playerUpdate, startApp...) se ejecutan en UN solo hilo, como en la
 * versión de escritorio. Implementada con wait/notify (sin
 * java.util.concurrent).
 */
public final class EventPump {

    public static final EventPump INSTANCE = new EventPump();

    private final List<Runnable> queue = new ArrayList<>();
    private boolean running = true;

    private EventPump() {
        Thread thread = new Thread(this::loop, "MIDlet-EventThread");
        thread.setDaemon(false);
        thread.start();
    }

    private void loop() {
        while (running) {
            Runnable r;
            synchronized (queue) {
                while (queue.isEmpty()) {
                    try {
                        queue.wait();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
                r = queue.remove(0);
            }
            try {
                r.run();
            } catch (Throwable t) {
                Canvas2D.error("error en callback: " + t);
            }
        }
    }

    /** Encola un callback; nunca bloquea al llamador. */
    public void post(Runnable r) {
        if (r == null) return;
        synchronized (queue) {
            queue.add(r);
            queue.notifyAll();
        }
    }
}
