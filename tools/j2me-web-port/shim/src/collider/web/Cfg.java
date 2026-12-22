package collider.web;

import java.util.HashMap;
import java.util.Map;

/**
 * Atributos del MANIFEST.MF del jar original (los que el juego lee con
 * MIDlet.getAppProperty).
 */
public final class Cfg {

    private static final Map<String, String> MANIFEST = new HashMap<>();

    static {
        MANIFEST.put("MIDlet-1", "Collider, icon.png, GameMIDlet");
        MANIFEST.put("MIDlet-Icon", "icon.png");
        MANIFEST.put("MIDlet-Name", "Collider");
        MANIFEST.put("MIDlet-Vendor", "HeroCraft");
        MANIFEST.put("MIDlet-Version", "1.1.1");
        MANIFEST.put("MIDlet-Data-Size", "8192");
        MANIFEST.put("MIDlet-Info-URL", "http://www.herocraft.com");
        MANIFEST.put("MIDlet-Install-Notify", "http://www.herocraft.com/logfile.php?");
        MANIFEST.put("Manifest-Version", "1.0");
        MANIFEST.put("MicroEdition-Configuration", "CLDC-1.0");
        MANIFEST.put("MicroEdition-Profile", "MIDP-2.0");
    }

    private Cfg() {
    }

    public static String getAppProperty(String key) {
        if (key == null) return null;
        String v = MANIFEST.get(key);
        if (v != null) return v;
        for (Map.Entry<String, String> e : MANIFEST.entrySet()) {
            if (e.getKey().equalsIgnoreCase(key)) return e.getValue();
        }
        return null;
    }

    public static String getScreenWidth() { return "240"; }
    public static String getScreenHeight() { return "320"; }
}
