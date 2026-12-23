package collider.web;

import java.util.HashMap;
import java.util.Map;

/**
 * Parche de System.getProperty: propiedades del "teléfono" que el juego
 * consulta (Nokia E62, como en el port de escritorio).
 */
public final class Sys {

    private static final Map<String, String> PHONE = new HashMap<>();

    static {
        PHONE.put("microedition.platform", "Nokia/E62");
        PHONE.put("microedition.profiles", "MIDP-2.0");
        PHONE.put("microedition.configuration", "CLDC-1.0");
        PHONE.put("microedition.encoding", "UTF-8");
        PHONE.put("microedition.locale", "en");
        PHONE.put("microedition.hostname", "localhost");
        PHONE.put("com.nokia.mid.ui.softkey1", "-6");
        PHONE.put("com.nokia.mid.ui.softkey2", "-7");
    }

    private Sys() {
    }

    /** System.getProperty(String) parcheado. */
    public static String prop(String key) {
        if (key == null) return null;
        String v = PHONE.get(key);
        if (v != null) return v;
        try {
            return System.getProperty(key);
        } catch (Throwable ignore) {
            return null;
        }
    }

    /** Thread.yield() parcheado: cede de verdad al planificador de TeaVM. */
    public static void yield() {
        try {
            Thread.sleep(8);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** System.exit(int) parcheado: cierre controlado en el navegador. */
    public static void exit(int code) {
        Canvas2D.log("System.exit(" + code + ") -> cierre controlado");
        Lifecycle.onMidletDestroyed();
    }
}
