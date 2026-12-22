package collider.web;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import org.teavm.jso.JSBody;

/**
 * Acceso a los recursos del juego embebidos en el propio HTML
 * (tabla global C4D_RES {ruta -> base64}). Sustituye al
 * Class.getResourceAsStream del teléfono.
 */
public final class Res {

    private static final Map<String, byte[]> CACHE = new HashMap<>();

    private Res() {
    }

    /**
     * Punto de entrada de las llamadas parcheadas del juego:
     * Class.getResourceAsStream(name) -> Res.get(clazz, name).
     */
    public static InputStream get(Object clazz, String name) {
        if (name == null) return null;
        byte[] b = bytes(name);
        return b == null ? null : new ByteArrayInputStream(b);
    }

    /** Bytes del recurso (con caché), o null si no existe. */
    public static byte[] bytes(String name) {
        if (name == null) return null;
        String key = normalize(name);
        byte[] cached = CACHE.get(key);
        if (cached != null) return cached;
        String b64 = resB64(key);
        if (b64 == null) {
            b64 = resB64(name);
            if (b64 == null) return null;
        }
        byte[] data;
        try {
            data = Base64.getDecoder().decode(b64);
        } catch (IllegalArgumentException e) {
            return null;
        }
        CACHE.put(key, data);
        return data;
    }

    static String normalize(String name) {
        String n = name;
        while (n.startsWith("/")) n = n.substring(1);
        return n;
    }

    @JSBody(params = "key", script = "return (typeof C4D_RES !== 'undefined' && C4D_RES[key]) || null;")
    private static native String resB64(String key);
}
