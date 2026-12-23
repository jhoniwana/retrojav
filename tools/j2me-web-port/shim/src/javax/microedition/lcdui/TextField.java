package javax.microedition.lcdui;

/**
 * TextField MIDP con edición directa por teclado manteniendo el look de
 * formulario S60.
 */
public class TextField extends Item {

    public static final int ANY = 0;
    public static final int EMAILADDR = 1;
    public static final int NUMERIC = 2;
    public static final int PHONENUMBER = 3;
    public static final int URL = 4;
    public static final int DECIMAL = 5;
    public static final int PASSWORD = 0x10000;
    public static final int UNEDITABLE = 0x20000;
    public static final int SENSITIVE = 0x40000;
    public static final int NON_PREDICTIVE = 0x80000;
    public static final int INITIAL_CAPS_WORD = 0x100000;
    public static final int INITIAL_CAPS_SENTENCE = 0x200000;

    private String text;
    private int maxSize;
    private int constraints;
    int caret;      // posición del cursor (para el render)
    boolean editing;

    public TextField(String label, String text, int maxSize, int constraints) {
        super(label);
        if (maxSize <= 0) throw new IllegalArgumentException();
        this.text = text == null ? "" : text;
        this.maxSize = maxSize;
        this.constraints = constraints;
        this.caret = this.text.length();
    }

    public String getString() {
        return text;
    }

    public void setString(String t) {
        this.text = t == null ? "" : t;
        this.caret = this.text.length();
        Display.refresh();
    }

    public int size() {
        return text.length();
    }

    public int getMaxSize() {
        return maxSize;
    }

    public int setMaxSize(int maxSize) {
        if (maxSize <= 0) throw new IllegalArgumentException();
        this.maxSize = maxSize;
        return maxSize;
    }

    public int getCaretPosition() {
        return 0;
    }

    public void setCaretPosition(int position) {
    }

    public int getConstraints() {
        return constraints;
    }

    public void setConstraints(int c) {
        this.constraints = c;
    }

    public void setChars(char[] data, int offset, int length) {
        this.text = new String(data, offset, length);
        this.caret = this.text.length();
        Display.refresh();
    }

    public void insert(String src, int position) {
        setString(text.substring(0, position) + src + text.substring(position));
    }

    public void delete(int offset, int length) {
        setString(text.substring(0, offset) + text.substring(offset + length));
    }

    public char[] getChars(char[] data) {
        if (data == null || data.length < text.length()) data = new char[text.length()];
        System.arraycopy(text.toCharArray(), 0, data, 0, text.length());
        return data;
    }

    // ---- edición por teclado ----

    void typeChar(char ch) {
        if ((constraints & UNEDITABLE) != 0) return;
        if (!allowed(ch)) return;
        if (text.length() >= maxSize) return;
        text = text.substring(0, caret) + ch + text.substring(caret);
        caret++;
        notifyChanged();
    }

    void backspace() {
        if ((constraints & UNEDITABLE) != 0) return;
        if (caret > 0 && caret <= text.length()) {
            text = text.substring(0, caret - 1) + text.substring(caret);
            caret--;
            notifyChanged();
        }
    }

    void moveCaret(int delta) {
        caret = Math.max(0, Math.min(text.length(), caret + delta));
        Display.refresh();
    }

    private boolean allowed(char ch) {
        int base = constraints & 0xFFFF;
        if (base == NUMERIC || base == PHONENUMBER || base == DECIMAL)
            return (ch >= '0' && ch <= '9') || ch == '+' || ch == '-' || ch == '.' || ch == '*'
                    || ch == '#' || ch == ' ';
        return ch >= 32 && ch < 127;
    }

    private void notifyChanged() {
        Form f = owner();
        if (f != null) f.fireItemChanged(this);
        Display.refresh();
    }

    // ---- render ----

    @Override
    int measureHeight(Font labelFont, Font textFont, int width) {
        int h = 0;
        if (getLabel() != null && !getLabel().isEmpty()) h += labelFont.getHeight() + 1;
        h += textFont.getHeight() + 12;
        return h + 4;
    }

    @Override
    void paint(Graphics g, int x, int y, int w, boolean focused, boolean pressed) {
        Font labelFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        Font textFont = Font.getFont(Font.FACE_MONOSPACE, Font.STYLE_PLAIN, Font.SIZE_SMALL);
        int cy = y + 2;
        if (getLabel() != null && !getLabel().isEmpty()) {
            g.setColor(0x444444);
            g.setFont(labelFont);
            g.drawString(getLabel(), x + 3, cy + labelFont.getBaselinePosition(), Graphics.LEFT | Graphics.BASELINE);
            cy += labelFont.getHeight() + 1;
        }
        // caja de texto
        boolean pass = (constraints & PASSWORD) != 0;
        StringBuilder shown = new StringBuilder();
        for (int i = 0; i < text.length(); i++) shown.append(pass ? '*' : text.charAt(i));
        String shownStr = shown.toString();
        int boxH = textFont.getHeight() + 11;
        g.setColor(focused ? 0x0055AA : 0x888888);
        g.drawRect(x + 3, cy, w - 8, boxH);
        g.setColor(0xFFFFFF);
        g.fillRect(x + 4, cy + 1, w - 10, boxH - 2);
        g.setColor(0x000000);
        g.setFont(textFont);
        g.setClip(x + 4, cy + 1, w - 10, boxH - 2);
        // desplazar si no cabe
        String visible = shownStr;
        while (visible.length() > 0 && textFont.stringWidth(visible) > w - 26) {
            visible = visible.substring(1);
        }
        int caretX = 6;
        if (!visible.isEmpty()) {
            int visOffset = shownStr.length() - visible.length();
            int rel = caret - visOffset;
            if (rel < 0) rel = 0;
            if (rel > visible.length()) rel = visible.length();
            caretX = 6 + textFont.stringWidth(visible.substring(0, rel));
        }
        g.drawString(visible, x + 6, cy + textFont.getBaselinePosition() + 5, Graphics.LEFT | Graphics.BASELINE);
        if (focused) {
            g.setColor(0x0055AA);
            g.fillRect(x + caretX, cy + 3, 1, textFont.getHeight() + 4);
        }
        g.setClip(0, 0, Display.SCREEN_WIDTH, Display.SCREEN_HEIGHT);
    }

    @Override
    boolean activate() {
        editing = !editing;
        return true;
    }
}
