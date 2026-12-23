package javax.microedition.lcdui;

/**
 * Spacer MIDP: espacio vacío con tamaño mínimo en un Form.
 */
public class Spacer extends Item {
    private final int minWidth;
    private final int minHeight;

    public Spacer(int minWidth, int minHeight) {
        super(null);
        if (minWidth < 0 || minHeight < 0) throw new IllegalArgumentException();
        this.minWidth = minWidth;
        this.minHeight = minHeight;
    }

    public void setMinimumSize(int minWidth, int minHeight) {
        if (minWidth < 0 || minHeight < 0) throw new IllegalArgumentException();
    }

    public int getPreferredWidth() {
        return minWidth;
    }

    public int getPreferredHeight() {
        return minHeight;
    }

    public void setPreferredSize(int w, int h) {
    }

    @Override
    int measureHeight(Font labelFont, Font textFont, int width) {
        return minHeight;
    }

    @Override
    void paint(Graphics g, int x, int y, int w, boolean focused, boolean pressed) {
    }
}
