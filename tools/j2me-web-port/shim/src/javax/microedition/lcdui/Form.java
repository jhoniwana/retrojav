package javax.microedition.lcdui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Form MIDP con navegación por foco, render S60 y scroll.
 */
public class Form extends Screen {

    private final List<Item> items = new ArrayList<>();
    private ItemStateListener itemStateListener;
    private int scrollY;

    private final Map<ChoiceGroup, Integer> choiceCursors = new HashMap<>();

    public Form(String title) {
        super(title);
    }

    public Form(String title, Item[] initial) {
        super(title);
        if (initial != null) {
            for (Item it : initial) append(it);
        }
    }

    public int append(Item item) {
        if (item == null) throw new NullPointerException();
        item.setOwner(this);
        items.add(item);
        if (focusIndex < 0) focusIndex = 0;
        Display.refresh();
        return items.size() - 1;
    }

    public int append(String str) {
        return append(new StringItem(null, str));
    }

    public int append(Image img) {
        return append(new ImageItem(null, img, Item.LAYOUT_DEFAULT, null));
    }

    public int append(String str, Image img) {
        return append(new ImageItem(null, img, Item.LAYOUT_DEFAULT, str));
    }

    public int append(Item item, int index) {
        // not standard; harmless overload guard (never referenced by bytecode)
        return append(item);
    }

    public void deleteAll() {
        for (Item it : items) it.setOwner(null);
        items.clear();
        focusIndex = -1;
        scrollY = 0;
        Display.refresh();
    }

    public void insert(int itemNum, Item item) {
        if (itemNum < 0 || itemNum > items.size()) throw new IndexOutOfBoundsException();
        item.setOwner(this);
        items.add(itemNum, item);
        if (focusIndex < 0) focusIndex = 0;
        Display.refresh();
    }

    public void delete(int itemNum) {
        if (itemNum < 0 || itemNum >= items.size()) throw new IndexOutOfBoundsException();
        items.remove(itemNum).setOwner(null);
        if (focusIndex >= items.size()) focusIndex = items.size() - 1;
        Display.refresh();
    }

    public Item get(int itemNum) {
        return items.get(itemNum);
    }

    public void set(int itemNum, Item item) {
        item.setOwner(this);
        items.set(itemNum, item);
        Display.refresh();
    }

    public int size() {
        return items.size();
    }

    public void setItemStateListener(ItemStateListener l) {
        this.itemStateListener = l;
    }

    // ---- interno ----

    void fireItemChanged(Item item) {
        ItemStateListener l = itemStateListener;
        if (l != null) l.itemStateChanged(item);
    }

    int choiceCursor(ChoiceGroup cg) {
        Integer c = choiceCursors.get(cg);
        return c == null ? 0 : c;
    }

    void setChoiceCursor(ChoiceGroup cg, int v) {
        choiceCursors.put(cg, v);
    }

    @Override
    protected void moveFocus(int delta) {
        if (items.isEmpty()) return;
        focusIndex = Math.max(0, Math.min(items.size() - 1, focusIndex + delta));
        Display.refresh();
    }

    @Override
    protected void activateFocused() {
        Item it = focusedItem();
        if (it instanceof ChoiceGroup) {
            ChoiceGroup cg = (ChoiceGroup) it;
            int cur = choiceCursor(cg);
            cg.setSelectedIndex(cur, !cg.isSelected(cur));
            fireItemChanged(cg);
        } else if (it != null) {
            it.activate();
        }
        Display.refresh();
    }

    @Override
    protected boolean onKeyPressed(int keyCode) {
        Item it = focusedItem();
        if (it instanceof ChoiceGroup) {
            ChoiceGroup cg = (ChoiceGroup) it;
            int cur = choiceCursor(cg);
            if (keyCode == Canvas.KEY_UP && cur > 0) {
                setChoiceCursor(cg, cur - 1);
                return true;
            }
            if (keyCode == Canvas.KEY_DOWN && cur < cg.size() - 1) {
                setChoiceCursor(cg, cur + 1);
                return true;
            }
            if (keyCode == Canvas.KEY_FIRE) {
                activateFocused();
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onTypedChar(char ch) {
        Item it = focusedItem();
        if (it instanceof TextField) {
            if (ch == '\b') ((TextField) it).backspace();
            else if (ch == '\n' || ch == '\r') { /* ignorar */ }
            else ((TextField) it).typeChar(ch);
        }
    }

    private Item focusedItem() {
        return focusIndex >= 0 && focusIndex < items.size() ? items.get(focusIndex) : null;
    }

    // ---- render ----

    @Override
    protected void renderTo(int screenSurf) {
        Graphics g = new Graphics(screenSurf, Display.SCREEN_WIDTH, Display.SCREEN_HEIGHT);
        Display.drawChrome(screenSurf, this, null);
        int cx = 0;
        int cy = Display.CHROME_TITLE_H;
        int cw = Display.SCREEN_WIDTH;
        int ch = Display.SCREEN_HEIGHT - Display.CHROME_TITLE_H - Display.CHROME_SOFT_H;
        g.setClip(cx, cy, cw, ch);
        g.setColor(0xEDEDED);
        g.fillRect(cx, cy, cw, ch);

        Font labelFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        Font textFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_MEDIUM);
        int y = cy + 2 - scrollY;
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            int h = it.measureHeight(labelFont, textFont, cw);
            boolean focused = i == focusIndex;
            if (focused) {
                g.setColor(0xC5D8F0);
                g.fillRect(cx + 1, y, cw - 2, h);
                g.setColor(0x0055AA);
                g.drawRect(cx + 1, y, cw - 2, h);
            }
            it.paint(g, cx, y, cw, focused, softPressed);
            y += h + 2;
        }
        g.setClip(0, 0, Display.SCREEN_WIDTH, Display.SCREEN_HEIGHT);
        Display.drawChromeSoftBarOnly(screenSurf, this);
    }
}
