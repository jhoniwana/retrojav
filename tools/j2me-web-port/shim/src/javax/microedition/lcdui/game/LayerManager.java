package javax.microedition.lcdui.game;

import java.util.ArrayList;
import java.util.List;
import javax.microedition.lcdui.Graphics;

/**
 * LayerManager MIDP game API: ventana de vista + lista de capas.
 */
public class LayerManager {

    private final List<Layer> layers = new ArrayList<>();
    private int viewX, viewY, viewW = 240, viewH = 320;

    public LayerManager() {
        setViewWindow(0, 0, 240, 320);
    }

    public void append(Layer l) {
        if (l == null) throw new NullPointerException();
        layers.add(l);
    }

    public void insert(Layer l, int index) {
        if (l == null) throw new NullPointerException();
        layers.add(index, l);
    }

    public void removeAt(int index) {
        layers.remove(index);
    }

    public Layer getLayerAt(int index) {
        return layers.get(index);
    }

    public int getSize() {
        return layers.size();
    }

    public void setViewWindow(int x, int y, int width, int height) {
        if (width < 0 || height < 0) throw new IllegalArgumentException();
        this.viewX = x;
        this.viewY = y;
        this.viewW = width;
        this.viewH = height;
    }

    public void paint(Graphics g, int x, int y) {
        int oldClipX = g.getClipX();
        int oldClipY = g.getClipY();
        int oldClipW = g.getClipWidth();
        int oldClipH = g.getClipHeight();
        int oldTx = g.getTranslateX();
        int oldTy = g.getTranslateY();
        // Layer coords are relative to the view window; translate once so
        // (viewX,viewY) lands at screen (x,y), then clip in the same space.
        g.translate(x - viewX - oldTx, y - viewY - oldTy);
        g.setClip(viewX, viewY, viewW, viewH);
        for (int i = 0; i < layers.size(); i++) {
            Layer l = layers.get(i);
            if (l != null && l.isVisible()) l.paint(g);
        }
        // restore translation & clip
        g.translate(oldTx - g.getTranslateX(), oldTy - g.getTranslateY());
        g.setClip(oldClipX, oldClipY, oldClipW, oldClipH);
    }
}
