package javax.microedition.lcdui;

/**
 * Gauge MIDP (barra de progreso / deslizador).
 */
public class Gauge extends Item {
    public static final int NOT_DEFINED = 0;

    private final boolean interactive;
    private final int maxValue;
    private int value;

    public Gauge(String label, boolean interactive, int maxValue, int initialValue) {
        super(label);
        if (maxValue <= 0) throw new IllegalArgumentException();
        if (initialValue < 0 || initialValue > maxValue) throw new IllegalArgumentException();
        this.interactive = interactive;
        this.maxValue = maxValue;
        this.value = initialValue;
    }

    public boolean isInteractive() {
        return interactive;
    }

    public int getMaxValue() {
        return maxValue;
    }

    public int getValue() {
        return value;
    }

    public void setValue(int value) {
        if (value < 0 || value > maxValue) throw new IllegalArgumentException();
        this.value = value;
        Display.refresh();
    }

    @Override
    boolean activate() {
        return false;
    }

    @Override
    int measureHeight(Font labelFont, Font textFont, int width) {
        return labelFont.getHeight() + 14;
    }

    @Override
    void paint(Graphics g, int x, int y, int w, boolean focused, boolean pressed) {
        Font labelFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        int cy = y + 2;
        if (getLabel() != null && !getLabel().isEmpty()) {
            g.setColor(0x444444);
            g.setFont(labelFont);
            g.drawString(getLabel(), x + 3, cy + labelFont.getBaselinePosition(),
                    Graphics.LEFT | Graphics.BASELINE);
            cy += labelFont.getHeight();
        }
        g.setColor(0xFFFFFF);
        g.fillRect(x + 4, cy + 2, w - 8, 9);
        g.setColor(0x0055AA);
        g.drawRect(x + 4, cy + 2, w - 8, 9);
        int fill = (w - 10) * value / maxValue;
        g.fillRect(x + 5, cy + 3, fill, 7);
    }
}
