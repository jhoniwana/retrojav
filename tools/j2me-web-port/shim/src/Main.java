

import collider.web.Canvas2D;
import collider.web.EventPump;
import collider.web.Lifecycle;
import javax.microedition.lcdui.Display;
import javax.microedition.midlet.MIDlet;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/**
 * Punto de entrada del port web: registra los callbacks del navegador
 * (frame, teclas, puntero), arranca el midlet y bloquea hasta el cierre.
 */
public final class Main {

    @JSFunctor
    public interface TickFn extends JSObject {
        void call();
    }

    @JSFunctor
    public interface KeyFn extends JSObject {
        void call(int code, boolean pressed);
    }

    @JSFunctor
    public interface KeyRepFn extends JSObject {
        void call(int code);
    }

    @JSFunctor
    public interface CharFn extends JSObject {
        void call(int ch);
    }

    @JSFunctor
    public interface PointerFn extends JSObject {
        void call(int x, int y, int kind);
    }

    @JSFunctor
    public interface VisibleFn extends JSObject {
        void call(int visible);
    }

    private Main() {
    }

    public static void main(String[] args) {
        Canvas2D.log("arrancando midlet GameMIDlet");
        // callbacks del navegador
        setTick(Main::onTick);
        setKey(Main::onKey);
        setKeyRep(Main::onKeyRep);
        setChar(Main::onChar);
        setPointer(Main::onPointer);
        setVisible(Main::onVisible);

        try {
            MIDlet midlet = new GameMIDlet();
            EventPump.INSTANCE.post(() -> {
                try {
                    Canvas2D.log("startApp");
                    midlet.portStartApp();
                } catch (Throwable t) {
                    Canvas2D.error("startApp falló: " + t);
                    bootFail("startApp: " + t);
                }
            });
        } catch (Throwable t) {
            throw t instanceof RuntimeException ? (RuntimeException) t : new RuntimeException(t);
        }

        // mantener vivo hasta el cierre del midlet
        while (!Lifecycle.isDestroyed()) {
            Lifecycle.waitForDestroy(60000);
        }
        Canvas2D.log("midlet finalizado");
    }

    private static void onTick() {
        try {
            Display.renderIfDirty();
        } catch (Throwable t) {
            Canvas2D.error("render: " + t);
        }
    }

    private static void onKey(int code, boolean pressed) {
        try {
            Display.deliverKey(code, pressed);
        } catch (Throwable t) {
            Canvas2D.error("key: " + t);
        }
    }

    private static void onKeyRep(int code) {
        try {
            Display.deliverKeyRepeated(code);
        } catch (Throwable t) {
            Canvas2D.error("keyRep: " + t);
        }
    }

    private static void onChar(int ch) {
        try {
            Display.deliverTypedChar((char) ch);
        } catch (Throwable t) {
            Canvas2D.error("char: " + t);
        }
    }

    private static void onPointer(int x, int y, int kind) {
        try {
            Display.deliverPointer(x, y, kind);
        } catch (Throwable t) {
            Canvas2D.error("pointer: " + t);
        }
    }

    private static void onVisible(int visible) {
        try {
            Display.notifyVisibility(visible != 0);
        } catch (Throwable t) {
            Canvas2D.error("visible: " + t);
        }
    }

    // ---- registro de callbacks ----

    @JSBody(params = "fn", script = "C4DJ.setTick(fn);")
    static native void setTick(TickFn fn);

    @JSBody(params = "fn", script = "C4DJ.setKey(fn);")
    static native void setKey(KeyFn fn);

    @JSBody(params = "fn", script = "C4DJ.setKeyRep(fn);")
    static native void setKeyRep(KeyRepFn fn);

    @JSBody(params = "fn", script = "C4DJ.setChar(fn);")
    static native void setChar(CharFn fn);

    @JSBody(params = "fn", script = "C4DJ.setPointer(fn);")
    static native void setPointer(PointerFn fn);

    @JSBody(params = "fn", script = "C4DJ.setVisible(fn);")
    static native void setVisible(VisibleFn fn);

    @JSBody(params = "msg", script = "C4DJ.bootFail(msg);")
    static native void bootFail(String msg);
}
