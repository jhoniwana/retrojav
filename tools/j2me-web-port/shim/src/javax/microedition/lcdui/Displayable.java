package javax.microedition.lcdui;

import java.util.ArrayList;
import java.util.List;

/**
 * Base de todo lo que se puede mostrar. Gestiona título, comandos y
 * notificaciones de mostrar/ocultar.
 */
public abstract class Displayable {

    private String title = "";
    private final List<Command> commands = new ArrayList<>();
    private CommandListener commandListener;
    private Ticker ticker;

    public void setTitle(String s) {
        this.title = s == null ? "" : s;
        Display.refresh();
    }

    public String getTitle() {
        return title;
    }

    public void setTicker(Ticker t) {
        this.ticker = t;
        Display.refresh();
    }

    public Ticker getTicker() {
        return ticker;
    }

    public void addCommand(Command cmd) {
        if (cmd == null) return;
        synchronized (commands) {
            if (!commands.contains(cmd)) commands.add(cmd);
        }
        Display.refresh();
    }

    public void removeCommand(Command cmd) {
        if (cmd == null) return;
        synchronized (commands) {
            commands.remove(cmd);
        }
        Display.refresh();
    }

    public void setCommandListener(CommandListener l) {
        this.commandListener = l;
    }

    // ---- API interna ----

    List<Command> commandList() {
        synchronized (commands) {
            return new ArrayList<>(commands);
        }
    }

    CommandListener commandListener() {
        return commandListener;
    }

    void fireCommand(Command c) {
        CommandListener l = commandListener;
        if (l != null) l.commandAction(c, this);
    }

    /** ¿Esta pantalla es la actual? */
    public boolean isShown() {
        return Display.primary() != null && Display.primary().getCurrent() == this
                && Display.isScreenVisible();
    }

    /** Ancho del área de contenido. */
    public int getWidth() {
        return Display.SCREEN_WIDTH;
    }

    /** Alto del área de contenido. */
    public int getHeight() {
        return Display.SCREEN_HEIGHT;
    }

    // ---- renderizado interno ----

    /** Dibuja esta pantalla al buffer del teléfono (320x240). */
    protected abstract void renderTo(int screenSurf);

    /** Notificaciones de visibilidad (se llaman desde la bomba de eventos). */
    protected void notifyShown() {
    }

    protected void notifyHidden() {
    }
}
