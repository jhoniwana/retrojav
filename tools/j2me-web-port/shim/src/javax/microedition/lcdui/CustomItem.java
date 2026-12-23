package javax.microedition.lcdui;

/**
 * CustomItem MIDP: item personalizado dibujado por el juego.
 */
public abstract class CustomItem extends Item {

    public static final int TRAVERSE_HORIZONTAL = 1;
    public static final int TRAVERSE_VERTICAL = 2;
    public static final int NONE = 0;
    public static final int UP = 1;
    public static final int DOWN = 6;
    public static final int LEFT = 2;
    public static final int RIGHT = 5;

    private int prefW = -1;
    private int prefH = -1;

    protected CustomItem(String label) {
        super(label);
    }

    protected abstract int getMinContentHeight();

    protected abstract int getMinContentWidth();

    protected abstract int getPrefContentHeight(int width);

    protected abstract int getPrefContentWidth(int height);

    protected abstract void paint(Graphics g, int w, int h);

    protected void sizeChanged(int w, int h) {
    }

    protected boolean traverse(int dir, int viewportWidth, int viewportHeight, int[] visRect_inout) {
        return false;
    }

    protected void traverseOut() {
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

    public int getInteractionModes() {
        return 0;
    }

    public void setPreferredSize(int w, int h) {
        prefW = w;
        prefH = h;
    }

    public int getPreferredWidth() {
        return prefW >= 0 ? prefW : getPrefContentWidth(0);
    }

    public int getPreferredHeight() {
        return prefH >= 0 ? prefH : getPrefContentHeight(0);
    }

    @Override
    int measureHeight(Font labelFont, Font textFont, int width) {
        return getPreferredHeight();
    }

    @Override
    void paint(Graphics g, int x, int y, int w, boolean focused, boolean pressed) {
        int oldTx = g.getTranslateX();
        int oldTy = g.getTranslateY();
        g.translate(x - oldTx, y - oldTy);
        paint(g, w, getPreferredHeight());
        g.translate(oldTx - g.getTranslateX(), oldTy - g.getTranslateY());
    }
}
