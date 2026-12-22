package javax.microedition.lcdui;

/**
 * Screen: base de las pantallas de alto nivel (Form, Alert) con navegación
 * por teclado estilo S60 y barra de softkeys.
 */
public abstract class Screen extends Displayable {

    // ---- estado de navegación ----
    protected int focusIndex = -1;   // ítem con foco (Form)
    protected boolean softPressed = false;

    protected Screen(String title) {
        setTitle(title);
    }

    @Override
    public int getWidth() {
        return Display.SCREEN_WIDTH;
    }

    @Override
    public int getHeight() {
        return Display.SCREEN_HEIGHT - Display.CHROME_TITLE_H - Display.CHROME_SOFT_H;
    }

    // ---- entrada (llamado desde la bomba de eventos) ----

    void handleKey(int keyCode, boolean pressed) {
        if (!pressed) {
            softPressed = false;
            onKeyReleased(keyCode);
            return;
        }
        softPressed = true;
        switch (keyCode) {
            case Canvas.KEY_SOFT_LEFT:
                fireSoftCommand(true);
                break;
            case Canvas.KEY_SOFT_RIGHT:
                fireSoftCommand(false);
                break;
            default:
                if (!onKeyPressed(keyCode)) {
                    // navegación genérica
                    if (keyCode == Canvas.KEY_UP) moveFocus(-1);
                    else if (keyCode == Canvas.KEY_DOWN) moveFocus(1);
                    else if (keyCode == Canvas.KEY_FIRE) activateFocused();
                }
                break;
        }
        Display.refresh();
    }

    void handleTypedChar(char ch) {
        onTypedChar(ch);
    }

    void handleSoftKey(boolean left) {
        handleKey(left ? Canvas.KEY_SOFT_LEFT : Canvas.KEY_SOFT_RIGHT, true);
    }

    protected boolean onKeyPressed(int keyCode) {
        return false;
    }

    protected void onKeyReleased(int keyCode) {
    }

    protected void onTypedChar(char ch) {
    }

    protected void moveFocus(int delta) {
    }

    protected void activateFocused() {
    }

    /** Dispara el comando de la softkey izquierda / derecha. */
    protected void fireSoftCommand(boolean left) {
        java.util.List<Command> cmds = commandList();
        if (cmds.isEmpty()) return;
        cmds.sort((a, b) -> Integer.compare(a.getPriority(), b.getPriority()));
        Command c = left ? cmds.get(0) : (cmds.size() > 1 ? cmds.get(1) : null);
        if (c != null) fireCommand(c);
    }
}
