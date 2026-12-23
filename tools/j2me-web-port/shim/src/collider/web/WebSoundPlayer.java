package collider.web;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import javax.microedition.media.Control;
import javax.microedition.media.Controllable;
import javax.microedition.media.MediaException;
import javax.microedition.media.Player;
import javax.microedition.media.PlayerListener;
import javax.microedition.media.control.MIDIControl;
import javax.microedition.media.control.ToneControl;
import javax.microedition.media.control.VolumeControl;
import org.teavm.jso.JSBody;

/**
 * Implementación de Player para el navegador: WAV (Web Audio
 * decodeAudioData) y MIDI (sintetizador C4DSynth). Los eventos
 * endOfMedia se entregan por la bomba de eventos, como en un teléfono.
 */
public abstract class WebSoundPlayer implements Player, Controllable {

    protected final List<PlayerListener> listeners = new ArrayList<>();
    protected volatile int state = UNREALIZED;
    protected int loopCount = 1;
    protected boolean closed;
    protected String name;

    private static int counter = 0;

    // ---- factory ----

    public static WebSoundPlayer create(InputStream data, String mimeType) throws MediaException {
        if (data == null) throw new MediaException("stream nulo");
        byte[] bytes = readAll(data);
        String mime = mimeType == null ? "" : mimeType.toLowerCase();
        if (mime.contains("midi")) {
            return new Midi(bytes);
        }
        if (mime.contains("wav") || mime.contains("x-wav") || mime.contains("basic")) {
            return new Wav(bytes);
        }
        if (mime.contains("amr") || mime.contains("mmf") || mime.contains("mp3")
                || mime.contains("aac") || mime.contains("ogg")) {
            // formatos no presentes en este juego: fallar para que el juego
            // pruebe la siguiente extensión (.wav), como haría un teléfono
            throw new MediaException("formato no soportado: " + mimeType);
        }
        throw new MediaException("mime no soportado: " + mimeType);
    }

    private static byte[] readAll(InputStream in) throws MediaException {
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        } catch (IOException e) {
            throw new MediaException("leyendo stream: " + e);
        }
    }

    // ---- común ----

    @Override
    public int getState() {
        return state;
    }

    @Override
    public void addPlayerListener(PlayerListener l) {
        if (l != null && !listeners.contains(l)) listeners.add(l);
    }

    @Override
    public void removePlayerListener(PlayerListener l) {
        listeners.remove(l);
    }

    @Override
    public void setLoopCount(int count) {
        if (count == 0) throw new IllegalArgumentException("loopCount 0 inválido");
        this.loopCount = count;
    }

    protected void fire(String event, Object data) {
        WebSoundPlayer self = this;
        EventPump.INSTANCE.post(() -> {
            for (PlayerListener l : self.listeners) {
                try {
                    l.playerUpdate(self, event, data);
                } catch (Throwable t) {
                    Canvas2D.error("[Media] listener error: " + t);
                }
            }
        });
    }

    @Override
    public void close() {
        deallocate();
        state = CLOSED;
        closed = true;
        listeners.clear();
    }

    protected void checkClosed() {
        if (closed) throw new IllegalStateException("player cerrado");
    }

    // ---- controles MMAPI ----

    private static final class VolCtl implements VolumeControl {
        private int level = 100;
        private boolean mute;
        public int setLevel(int v) { level = Math.max(0, Math.min(100, v)); return level; }
        public int getLevel() { return level; }
        public void setMute(boolean m) { mute = m; }
        public boolean isMuted() { return mute; }
    }

    private static final class ToneCtl implements ToneControl {
        public void setSequence(byte[] seq) { }
        public void setSequence(byte[] seq, int off, int len) { }
    }

    private static final class MidiCtl implements MIDIControl {
        public boolean isBankQuerySupported() { return false; }
        public int[] getBankList(boolean custom) { return new int[0]; }
        public int getProgram(int bank, int program, int channel) { return 0; }
        public int[] getProgramList(int bank) { return new int[0]; }
        public String getProgramName(int bank, int program, int channel) { return ""; }
        public String getKeyName(int bank, int program, int key) { return ""; }
        public void sendKey(int key, int channel) { }
        public void sendControlChange(int control, int value, int channel) { }
        public void sendProgramChange(int bank, int program, int channel) { }
        public int getChannelVolume(int channel) { return 100; }
        public void setChannelVolume(int channel, int volume) { }
        public int[] getChannelVolumes() { return new int[16]; }
        public void setProgram(int bank, int program, int channel) { }
    }

    private final VolumeControl volumeControl = new VolCtl();
    private final ToneControl toneControl = new ToneCtl();
    private final MIDIControl midiControl = new MidiCtl();

    @Override
    public Control getControl(String controlType) {
        if (controlType == null) return null;
        String t = controlType.toLowerCase();
        if (t.endsWith("volumecontrol")) return volumeControl;
        if (t.endsWith("tonecontrol")) return toneControl;
        if (t.endsWith("midicontrol")) return midiControl;
        return null;
    }

    @Override
    public Control[] getControls() {
        return new Control[]{volumeControl, toneControl, midiControl};
    }

    /** Nombre único de la instancia para el lado JS. */
    protected static String nextName(String prefix) {
        synchronized (WebSoundPlayer.class) {
            return prefix + (counter++);
        }
    }

    // ================= MIDI =================

    public static final class Midi extends WebSoundPlayer {

        private final double durationSec;
        private volatile int generation;

        public Midi(byte[] data) throws MediaException {
            // validar cabecera como haría un teléfono real (datos de otra
            // extensión -> fallo inmediato)
            if (data.length < 14 || data[0] != 'M' || data[1] != 'T'
                    || data[2] != 'h' || data[3] != 'd') {
                throw new MediaException("datos MIDI inválidos");
            }
            name = nextName("mid");
            String b64 = Base64.getEncoder().encodeToString(data);
            double d = loadMidi(name, b64);
            if (d < 0) throw new MediaException("datos MIDI inválidos");
            durationSec = d;
        }

        @JSBody(params = {"name", "b64"}, script = "return C4DSynth.load(name, b64);")
        private static native double loadMidi(String name, String b64);

        @JSBody(params = {"name", "loopCount"}, script = "C4DSynth.play(name, loopCount|0);")
        private static native void playMidi(String name, int loopCount);

        @JSBody(params = "name", script = "C4DSynth.stop();")
        private static native void stopMidi(String name);

        @Override
        public void realize() throws MediaException {
            checkClosed();
            if (state == UNREALIZED) state = REALIZED;
        }

        @Override
        public void prefetch() throws MediaException {
            checkClosed();
            realize();
            state = PREFETCHED;
        }

        @Override
        public synchronized void start() throws MediaException {
            checkClosed();
            if (state == STARTED) return;
            prefetch();
            int gen = ++generation;
            playMidi(name, loopCount);
            state = STARTED;
            fire(PlayerListener.STARTED, 0L);
            if (loopCount >= 0) {
                // fin de medio tras loopCount+1 pasadas
                final double totalMs = durationSec * 1000.0 * (loopCount + 1);
                final int myGen = gen;
                Thread watchdog = new Thread(() -> {
                    try {
                        Thread.sleep((long) totalMs);
                    } catch (InterruptedException e) {
                        return;
                    }
                    if (myGen == generation && state == STARTED) {
                        state = PREFETCHED;
                        fire(PlayerListener.END_OF_MEDIA, getMediaTime());
                    }
                }, "Midi-EOM");
                watchdog.setDaemon(true);
                watchdog.start();
            }
        }

        @Override
        public synchronized void stop() throws MediaException {
            if (state != STARTED) return;
            generation++;
            stopMidi(name);
            state = PREFETCHED;
            fire(PlayerListener.STOPPED, getMediaTime());
        }

        @Override
        public void deallocate() {
            generation++;
            try {
                stopMidi(name);
            } catch (Throwable ignore) {
            }
            if (!closed && state != UNREALIZED) state = REALIZED;
        }

        @Override
        public long setMediaTime(long now) throws MediaException {
            return 0;
        }

        @Override
        public long getMediaTime() {
            return 0;
        }

        @Override
        public long getDuration() {
            return (long) (durationSec * 1e6);
        }

        @Override
        public String getContentType() {
            return "audio/midi";
        }
    }

    // ================= WAV =================

    public static final class Wav extends WebSoundPlayer {

        private final byte[] data;
        private final double durationSec;
        private volatile int generation;

        public Wav(byte[] data) throws MediaException {
            if (data.length < 44 || data[0] != 'R' || data[1] != 'I' || data[2] != 'F'
                    || data[3] != 'F' || data[8] != 'W' || data[9] != 'A' || data[10] != 'V'
                    || data[11] != 'E') {
                throw new MediaException("WAV inválido");
            }
            this.data = data;
            this.durationSec = wavDuration(data);
            name = nextName("wav");
        }

        private static double wavDuration(byte[] d) {
            try {
                // buscar el chunk "data" y leer sample rate/canales/bits
                int pos = 12;
                int sampleRate = 11025;
                int bits = 8;
                int channels = 1;
                int dataLen = 0;
                while (pos + 8 <= d.length) {
                    String id = new String(d, pos, 4, "ISO-8859-1");
                    int len = leInt(d, pos + 4);
                    if (id.equals("fmt ") && pos + 24 <= d.length) {
                        channels = leShort(d, pos + 10);
                        sampleRate = leInt(d, pos + 12);
                        bits = leShort(d, pos + 22);
                    } else if (id.equals("data")) {
                        dataLen = len;
                        break;
                    }
                    pos += 8 + len + (len & 1);
                }
                int frameSize = Math.max(1, channels * bits / 8);
                if (sampleRate <= 0) sampleRate = 11025;
                return dataLen / (double) frameSize / sampleRate;
            } catch (Exception e) {
                return 0.5;
            }
        }

        private static int leInt(byte[] d, int p) {
            return (d[p] & 0xFF) | ((d[p + 1] & 0xFF) << 8)
                    | ((d[p + 2] & 0xFF) << 16) | ((d[p + 3] & 0xFF) << 24);
        }

        private static int leShort(byte[] d, int p) {
            return (d[p] & 0xFF) | ((d[p + 1] & 0xFF) << 8);
        }

        @Override
        public void realize() throws MediaException {
            checkClosed();
            if (state == UNREALIZED) state = REALIZED;
        }

        @Override
        public void prefetch() throws MediaException {
            checkClosed();
            realize();
            if (state == REALIZED) {
                String b64 = Base64.getEncoder().encodeToString(data);
                wavLoad(name, b64);
                state = PREFETCHED;
            }
        }

        @Override
        public synchronized void start() throws MediaException {
            checkClosed();
            if (state == STARTED) return;
            prefetch();
            int gen = ++generation;
            wavPlay(name, loopCount, durationSec);
            state = STARTED;
            fire(PlayerListener.STARTED, 0L);
            if (loopCount >= 0) {
                final double totalMs = durationSec * 1000.0 * (loopCount + 1);
                final int myGen = gen;
                Thread watchdog = new Thread(() -> {
                    try {
                        Thread.sleep((long) totalMs);
                    } catch (InterruptedException e) {
                        return;
                    }
                    if (myGen == generation && state == STARTED) {
                        state = PREFETCHED;
                        fire(PlayerListener.END_OF_MEDIA, getMediaTime());
                    }
                }, "Wav-EOM");
                watchdog.setDaemon(true);
                watchdog.start();
            }
        }

        @Override
        public synchronized void stop() throws MediaException {
            if (state != STARTED) return;
            generation++;
            wavStop(name);
            state = PREFETCHED;
            fire(PlayerListener.STOPPED, getMediaTime());
        }

        @Override
        public void deallocate() {
            generation++;
            try {
                wavStop(name);
            } catch (Throwable ignore) {
            }
            if (!closed && state != UNREALIZED) state = REALIZED;
        }

        @Override
        public long setMediaTime(long now) throws MediaException {
            return 0;
        }

        @Override
        public long getMediaTime() {
            return 0;
        }

        @Override
        public long getDuration() {
            return (long) (durationSec * 1e6);
        }

        @Override
        public String getContentType() {
            return "audio/x-wav";
        }

        @JSBody(params = {"name", "b64"}, script = "C4DJ.wavLoad(name, b64);")
        private static native void wavLoad(String name, String b64);

        @JSBody(params = {"name", "loopCount", "durationSec"},
                script = "C4DJ.wavPlay(name, loopCount|0, +durationSec);")
        private static native void wavPlay(String name, int loopCount, double durationSec);

        @JSBody(params = "name", script = "C4DJ.wavStop(name);")
        private static native void wavStop(String name);
    }
}
