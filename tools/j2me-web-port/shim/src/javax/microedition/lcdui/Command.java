package javax.microedition.lcdui;

/**
 * Comando MIDP (etiqueta + tipo + prioridad).
 */
public class Command {

    public static final int SCREEN = 1;
    public static final int BACK = 2;
    public static final int CANCEL = 3;
    public static final int OK = 4;
    public static final int HELP = 5;
    public static final int STOP = 6;
    public static final int EXIT = 7;
    public static final int ITEM = 8;

    private final String label;
    private final String shortLabel;
    private final int type;
    private final int priority;

    public Command(String label, int type, int priority) {
        this(label, label, type, priority);
    }

    public Command(String label, String shortLabel, int type, int priority) {
        if (label == null) throw new NullPointerException();
        this.label = label;
        this.shortLabel = shortLabel == null ? label : shortLabel;
        this.type = type;
        this.priority = priority;
    }

    public String getLabel() { return label; }
    public String getShortLabel() { return shortLabel; }
    public int getCommandType() { return type; }
    public int getPriority() { return priority; }
}
