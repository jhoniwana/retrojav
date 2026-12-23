package javax.microedition.lcdui;

/**
 * DateField MIDP minimal para formularios de configuración / nombres.
 */
public class DateField extends Item {
    public static final int DATE_TIME = 1;
    public static final int DATE = 2;
    public static final int TIME = 3;

    private long date;
    private final int mode;
    private int inputMode;

    public DateField(String label, int mode) {
        this(label, mode, java.util.TimeZone.getDefault());
    }

    public DateField(String label, int mode, java.util.TimeZone timeZone) {
        super(label);
        if (mode != DATE_TIME && mode != DATE && mode != TIME) throw new IllegalArgumentException();
        this.mode = mode;
        this.date = System.currentTimeMillis();
    }

    public long getDate() {
        return date;
    }

    public void setDate(long date) {
        this.date = date;
        Display.refresh();
    }

    public int getInputMode() {
        return inputMode;
    }

    public void setInputMode(int mode) {
        this.inputMode = mode;
    }

    @Override
    int measureHeight(Font labelFont, Font textFont, int width) {
        return labelFont.getHeight() + textFont.getHeight() + 8;
    }

    @Override
    void paint(Graphics g, int x, int y, int w, boolean focused, boolean pressed) {
        Font labelFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        Font textFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_MEDIUM);
        int cy = y + 2;
        if (getLabel() != null && !getLabel().isEmpty()) {
            g.setColor(0x444444);
            g.setFont(labelFont);
            g.drawString(getLabel(), x + 3, cy + labelFont.getBaselinePosition(),
                    Graphics.LEFT | Graphics.BASELINE);
            cy += labelFont.getHeight();
        }
        g.setColor(0x000000);
        g.setFont(textFont);
        String txt = mode == TIME ? "00:00" : (mode == DATE ? "2005-01-01" : "2005-01-01 00:00");
        g.drawString(txt, x + 5, cy + textFont.getBaselinePosition(),
                Graphics.LEFT | Graphics.BASELINE);
    }
}
