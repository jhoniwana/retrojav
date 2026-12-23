package javax.microedition.lcdui;

/**
 * TextBox MIDP: pantalla de edición de texto (nombres, códigos).
 */
public class TextBox extends Screen {

    private final StringBuffer buffer = new StringBuffer();
    private final int maxSize;
    private int constraints;
    private String initialInputMode;
    private int caret;

    public TextBox(String title, String text, int maxSize, int constraints) {
        super(title);
        if (maxSize < 0) throw new IllegalArgumentException();
        this.maxSize = maxSize;
        this.constraints = constraints;
        if (text != null) setString(text);
    }

    public void setString(String text) {
        buffer.setLength(0);
        if (text != null) {
            int n = Math.min(text.length(), maxSize);
            buffer.append(text, 0, n);
        }
        caret = buffer.length();
        Display.refresh();
    }

    public String getString() {
        return buffer.toString();
    }

    public int size() {
        return buffer.length();
    }

    public int getMaxSize() {
        return maxSize;
    }

    public void setConstraints(int constraints) {
        this.constraints = constraints;
    }

    public int getConstraints() {
        return constraints;
    }

    public void setInitialInputMode(String characterSubset) {
        this.initialInputMode = characterSubset;
    }

    public String getInitialInputMode() {
        return initialInputMode;
    }

    @Override
    protected boolean onKeyPressed(int keyCode) {
        if (keyCode == Canvas.KEY_SOFT_LEFT || keyCode == Canvas.KEY_SOFT_RIGHT) return false;
        if (keyCode == Canvas.KEY_CLEAR) {
            // borrar último carácter (tecla C mapeada a KEY_CLEAR)
            backspace();
            return true;
        }
        if (keyCode == Canvas.KEY_FIRE) return true;
        return false;
    }

    @Override
    protected void onTypedChar(char ch) {
        if (ch == '\b' || ch == 127) {
            backspace();
        } else if (ch == '\n' || ch == '\r') {
            // confirmar: nada especial
        } else if (buffer.length() < maxSize) {
            buffer.append(ch);
            caret = buffer.length();
            Display.refresh();
        }
    }

    private void backspace() {
        if (buffer.length() > 0) {
            buffer.deleteCharAt(buffer.length() - 1);
            caret = buffer.length();
            Display.refresh();
        }
    }

    @Override
    protected void renderTo(int screenSurf) {
        Graphics g = new Graphics(screenSurf, Display.SCREEN_WIDTH, Display.SCREEN_HEIGHT);
        Display.drawChrome(screenSurf, this, null);
        int top = Display.CHROME_TITLE_H;
        int h = Display.SCREEN_HEIGHT - top - Display.CHROME_SOFT_H;
        g.setClip(0, top, Display.SCREEN_WIDTH, h);
        g.setColor(0xFFFFFF);
        g.fillRect(0, top, Display.SCREEN_WIDTH, h);
        g.setColor(0x0055AA);
        g.drawRect(2, top + 2, Display.SCREEN_WIDTH - 4, h - 4);
        g.setColor(0x000000);
        Font f = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_MEDIUM);
        g.setFont(f);
        String s = buffer.toString();
        g.drawString(s, 8, top + 20, Graphics.LEFT | Graphics.TOP);
        g.setClip(0, 0, Display.SCREEN_WIDTH, Display.SCREEN_HEIGHT);
        Display.drawChromeSoftBarOnly(screenSurf, this);
    }
}
