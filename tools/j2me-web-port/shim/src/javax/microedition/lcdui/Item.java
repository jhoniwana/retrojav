package javax.microedition.lcdui;

/**
 * Item MIDP: componente dentro de un Form.
 */
public abstract class Item {

    public static final int LAYOUT_DEFAULT = 0;
    public static final int LAYOUT_LEFT = 1;
    public static final int LAYOUT_RIGHT = 2;
    public static final int LAYOUT_CENTER = 4;
    public static final int LAYOUT_TOP = 16;
    public static final int LAYOUT_BOTTOM = 32;
    public static final int LAYOUT_VCENTER = 8;
    public static final int LAYOUT_NEWLINE_BEFORE = 256;
    public static final int LAYOUT_NEWLINE_AFTER = 512;
    public static final int LAYOUT_VSHRINK = 1024;
    public static final int LAYOUT_VEXPAND = 2048;
    public static final int LAYOUT_HSHRINK = 4096;
    public static final int LAYOUT_HEXPAND = 8192;
    public static final int LAYOUT_VNEWLINE = 16384;

    private String label;
    private Form owner;

    protected Item(String label) {
        this.label = label == null ? "" : label;
    }

    public void setLabel(String label) {
        this.label = label == null ? "" : label;
        Display.refresh();
    }

    public String getLabel() {
        return label;
    }

    public void addCommand(Command cmd) { /* no usado */ }

    public void removeCommand(Command cmd) { /* no usado */ }

    public void setDefaultCommand(Command cmd) { /* no usado */ }

    public void setItemCommandListener(ItemCommandListener l) { /* no usado */ }

    public void setLayout(int layout) { /* no usado */ }

    public int getLayout() {
        return LAYOUT_DEFAULT;
    }

    public int getPreferredWidth() {
        return 0;
    }

    public int getPreferredHeight() {
        return 0;
    }

    public void setPreferredSize(int w, int h) { /* no usado */ }

    // ---- interno ----

    void setOwner(Form f) {
        this.owner = f;
    }

    Form owner() {
        return owner;
    }

    /** altura del ítem en el formulario, con las fuentes dadas. */
    abstract int measureHeight(Font labelFont, Font textFont, int width);

    /** dibuja el ítem en (x,y,w). */
    abstract void paint(Graphics g, int x, int y, int w, boolean focused, boolean pressed);

    /** maneja FIRE sobre el ítem. */
    boolean activate() {
        return false;
    }
}
