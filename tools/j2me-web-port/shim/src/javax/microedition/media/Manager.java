package javax.microedition.media;

import collider.web.WebSoundPlayer;
import java.io.InputStream;

/**
 * Manager MMAPI: crea Players a partir de streams y MIME types.
 */
public final class Manager {

    private Manager() {
    }

    public static Player createPlayer(InputStream stream, String type) throws MediaException {
        // validar igual que un teléfono: tipos desconocidos o datos inválidos fallan
        return WebSoundPlayer.create(stream, type);
    }

    public static Player createPlayer(String locator) throws MediaException {
        throw new MediaException("no soportado: " + locator);
    }

    public static String[] getSupportedContentTypes(String protocol) {
        return new String[]{"audio/midi", "audio/x-wav"};
    }

    public static String[] getSupportedProtocols(String content_type) {
        return new String[]{"device"};
    }

    public static void playTone(int note, int duration, int volume) throws MediaException {
        // tonos DTMF/juegos: no usados aquí
        throw new MediaException("playTone no soportado");
    }
}
