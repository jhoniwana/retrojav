package javax.microedition.lcdui;

/**
 * Canvas MIDP: pantalla de bajo nivel con eventos de teclado y puntero.
 * Los códigos de tecla siguen la convención Nokia S60:
 * flechas -1..-4, FIRE -5, softkeys -6/-7, GAME_A..D -9..-12.
 */
public abstract class Canvas extends Displayable {

    public static final int UP = 1;
    public static final int DOWN = 6;
    public static final int LEFT = 2;
    public static final int RIGHT = 5;
    public static final int FIRE = 8;
    public static final int GAME_A = 9;
    public static final int GAME_B = 10;
    public static final int GAME_C = 11;
    public static final int GAME_D = 12;

    public static final int KEY_NUM0 = 48;
    public static final int KEY_NUM1 = 49;
    public static final int KEY_NUM2 = 50;
    public static final int KEY_NUM3 = 51;
    public static final int KEY_NUM4 = 52;
    public static final int KEY_NUM5 = 53;
    public static final int KEY_NUM6 = 54;
    public static final int KEY_NUM7 = 55;
    public static final int KEY_NUM8 = 56;
    public static final int KEY_NUM9 = 57;
    public static final int KEY_STAR = 42;
    public static final int KEY_POUND = 35;

    // códigos de tecla del dispositivo (Nokia S60)
    public static final int KEY_UP = -1;
    public static final int KEY_DOWN = -2;
    public static final int KEY_LEFT = -3;
    public static final int KEY_RIGHT = -4;
    public static final int KEY_FIRE = -5;
    public static final int KEY_SOFT_LEFT = -6;
    public static final int KEY_SOFT_RIGHT = -7;
    public static final int KEY_CLEAR = -8;
    public static final int KEY_GAME_A = -9;
    public static final int KEY_GAME_B = -10;
    public static final int KEY_GAME_C = -11;
    public static final int KEY_GAME_D = -12;

    public static final int UP_PRESSED = 0x0002;
    public static final int DOWN_PRESSED = 0x0040;
    public static final int LEFT_PRESSED = 0x0004;
    public static final int RIGHT_PRESSED = 0x0020;
    public static final int FIRE_PRESSED = 0x0100;
    public static final int GAME_A_PRESSED = 0x0200;
    public static final int GAME_B_PRESSED = 0x0400;
    public static final int GAME_C_PRESSED = 0x0800;
    public static final int GAME_D_PRESSED = 0x1000;
    public static final int KEY_NUM1_PRESSED = 0x0002;
    public static final int KEY_NUM2_PRESSED = 0x0004;
    public static final int KEY_NUM3_PRESSED = 0x0008;
    public static final int KEY_NUM4_PRESSED = 0x0010;
    public static final int KEY_NUM5_PRESSED = 0x0020;
    public static final int KEY_NUM6_PRESSED = 0x0040;
    public static final int KEY_NUM7_PRESSED = 0x0080;
    public static final int KEY_NUM8_PRESSED = 0x0100;
    public static final int KEY_NUM9_PRESSED = 0x0200;
    public static final int KEY_STAR_PRESSED = 0x0400;
    public static final int KEY_NUM0_PRESSED = 0x0800;
    public static final int KEY_POUND_PRESSED = 0x1000;

    private int keyStates = 0;

    protected boolean fullScreenMode = false;

    // buffer de contenido cacheado (se recrea al cambiar de tamaño)
    private Image contentBuffer;

    protected Canvas() {
    }

    // ---- dimensiones (respetan el modo de pantalla completa) ----

    @Override
    public int getWidth() {
        return Display.SCREEN_WIDTH;
    }

    @Override
    public int getHeight() {
        return fullScreenMode
                ? Display.SCREEN_HEIGHT
                : Display.SCREEN_HEIGHT - Display.CHROME_TITLE_H - Display.CHROME_SOFT_H;
    }

    public boolean isFullScreenMode() {
        return fullScreenMode;
    }

    public void setFullScreenMode(boolean mode) {
        if (this.fullScreenMode == mode) return;
        this.fullScreenMode = mode;
        contentBuffer = null;
        onSizeChanged(getWidth(), getHeight());
    }

    // ---- acciones de juego ----

    public int getGameAction(int keyCode) {
        switch (keyCode) {
            case KEY_UP: return UP;
            case KEY_DOWN: return DOWN;
            case KEY_LEFT: return LEFT;
            case KEY_RIGHT: return RIGHT;
            case KEY_FIRE: return FIRE;
            case KEY_GAME_A: return GAME_A;
            case KEY_GAME_B: return GAME_B;
            case KEY_GAME_C: return GAME_C;
            case KEY_GAME_D: return GAME_D;
            default: return 0;
        }
    }

    public int getKeyCode(int gameAction) {
        switch (gameAction) {
            case UP: return KEY_UP;
            case DOWN: return KEY_DOWN;
            case LEFT: return KEY_LEFT;
            case RIGHT: return KEY_RIGHT;
            case FIRE: return KEY_FIRE;
            case GAME_A: return KEY_GAME_A;
            case GAME_B: return KEY_GAME_B;
            case GAME_C: return KEY_GAME_C;
            case GAME_D: return KEY_GAME_D;
            default: throw new IllegalArgumentException("gameAction inválido: " + gameAction);
        }
    }

    public String getKeyName(int keyCode) {
        switch (keyCode) {
            case KEY_UP: return "Up";
            case KEY_DOWN: return "Down";
            case KEY_LEFT: return "Left";
            case KEY_RIGHT: return "Right";
            case KEY_FIRE: return "Select";
            case KEY_SOFT_LEFT: return "Soft1";
            case KEY_SOFT_RIGHT: return "Soft2";
            case KEY_CLEAR: return "C";
            default:
                if (keyCode >= 32 && keyCode <= 126) return String.valueOf((char) keyCode);
                return "?" + keyCode;
        }
    }

    // ---- eventos que el juego sobreescribe ----

    public int getKeyStates() {
        return keyStates;
    }

    void updateKeyState(int keyCode, boolean pressed) {
        int mask = 0;
        switch (keyCode) {
            case KEY_UP: mask = UP_PRESSED; break;
            case KEY_DOWN: mask = DOWN_PRESSED; break;
            case KEY_LEFT: mask = LEFT_PRESSED; break;
            case KEY_RIGHT: mask = RIGHT_PRESSED; break;
            case KEY_FIRE: mask = FIRE_PRESSED; break;
            case KEY_GAME_A: mask = GAME_A_PRESSED; break;
            case KEY_GAME_B: mask = GAME_B_PRESSED; break;
            case KEY_GAME_C: mask = GAME_C_PRESSED; break;
            case KEY_GAME_D: mask = GAME_D_PRESSED; break;
            case KEY_NUM0: mask = KEY_NUM0_PRESSED; break;
            case KEY_NUM1: mask = KEY_NUM1_PRESSED; break;
            case KEY_NUM2: mask = KEY_NUM2_PRESSED; break;
            case KEY_NUM3: mask = KEY_NUM3_PRESSED; break;
            case KEY_NUM4: mask = KEY_NUM4_PRESSED; break;
            case KEY_NUM5: mask = KEY_NUM5_PRESSED; break;
            case KEY_NUM6: mask = KEY_NUM6_PRESSED; break;
            case KEY_NUM7: mask = KEY_NUM7_PRESSED; break;
            case KEY_NUM8: mask = KEY_NUM8_PRESSED; break;
            case KEY_NUM9: mask = KEY_NUM9_PRESSED; break;
            case KEY_STAR: mask = KEY_STAR_PRESSED; break;
            case KEY_POUND: mask = KEY_POUND_PRESSED; break;
            default: mask = 0;
        }
        if (pressed) keyStates |= mask;
        else keyStates &= ~mask;
    }

    public boolean isDoubleBuffered() {
        return true;
    }

    public boolean hasPointerEvents() {
        return true;
    }

    public boolean hasPointerMotionEvents() {
        return true;
    }

    public boolean hasRepeatEvents() {
        return true;
    }

    protected void keyPressed(int keyCode) {
    }

    protected void keyReleased(int keyCode) {
    }

    protected void keyRepeated(int keyCode) {
    }

    protected void pointerPressed(int x, int y) {
    }

    protected void pointerReleased(int x, int y) {
    }

    protected void pointerDragged(int x, int y) {
    }

    protected void showNotify() {
    }

    protected void hideNotify() {
    }

    protected void sizeChanged(int w, int h) {
    }

    protected abstract void paint(Graphics g);

    // ---- repintado ----

    public void repaint() {
        repaint(0, 0, getWidth(), getHeight());
    }

    public void repaint(int x, int y, int w, int h) {
        Display.refresh();
    }

    public void serviceRepaints() {
        Display.serviceRepaintsNow();
    }

    // ---- interno ----

    protected void onSizeChanged(int w, int h) {
        Display.postToPump(() -> sizeChanged(w, h));
    }

    @Override
    protected void notifyShown() {
        Display.postToPump(this::showNotify);
    }

    @Override
    protected void notifyHidden() {
        Display.postToPump(this::hideNotify);
    }

    @Override
    protected void renderTo(int screenSurf) {
        // Canvas clásico: pintar en un buffer de contenido cacheado
        int cw = Math.max(1, getWidth());
        int chh = Math.max(1, getHeight());
        if (contentBuffer == null || contentBuffer.getWidth() != cw
                || contentBuffer.getHeight() != chh) {
            contentBuffer = Image.createImage(cw, chh);
        }
        Graphics mg = contentBuffer.getGraphics();
        mg.resetForFrame();
        paint(mg);
        Display.blitContentWithChrome(screenSurf, this, contentBuffer);
    }
}
