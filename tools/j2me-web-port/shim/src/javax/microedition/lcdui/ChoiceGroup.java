package javax.microedition.lcdui;

import java.util.ArrayList;
import java.util.List;

/**
 * ChoiceGroup MIDP (EXCLUSIVE radio / MULTIPLE checkboxes).
 */
public class ChoiceGroup extends Item implements Choice {

    private final int type;
    private final List<String> strings = new ArrayList<>();
    private final List<Image> images = new ArrayList<>();
    private final List<Boolean> selected = new ArrayList<>();

    public ChoiceGroup(String label, int choiceType) {
        super(label);
        this.type = choiceType;
    }

    public int append(String stringPart, Image imagePart) {
        strings.add(stringPart == null ? "" : stringPart);
        images.add(imagePart);
        selected.add(Boolean.FALSE);
        Display.refresh();
        return strings.size() - 1;
    }

    public void insert(int elementNum, String stringPart, Image imagePart) {
        strings.add(elementNum, stringPart == null ? "" : stringPart);
        images.add(elementNum, imagePart);
        selected.add(elementNum, Boolean.FALSE);
        Display.refresh();
    }

    public void delete(int elementNum) {
        strings.remove(elementNum);
        images.remove(elementNum);
        selected.remove(elementNum);
        Display.refresh();
    }

    public void deleteAll() {
        strings.clear();
        images.clear();
        selected.clear();
        Display.refresh();
    }

    public void set(int elementNum, String stringPart, Image imagePart) {
        strings.set(elementNum, stringPart == null ? "" : stringPart);
        images.set(elementNum, imagePart);
        Display.refresh();
    }

    public boolean isSelected(int elementNum) {
        return selected.get(elementNum);
    }

    public void setSelectedIndex(int elementNum, boolean sel) {
        if (type == EXCLUSIVE && sel) {
            for (int i = 0; i < selected.size(); i++) selected.set(i, i == elementNum);
        } else {
            selected.set(elementNum, sel);
        }
        Display.refresh();
    }

    public int getSelectedIndex() {
        for (int i = 0; i < selected.size(); i++) if (selected.get(i)) return i;
        return -1;
    }

    public void setSelectedIndex(int elementNum, boolean sel, boolean notifyCommand) {
        setSelectedIndex(elementNum, sel);
    }

    public int getSelectedFlags(boolean[] selectedArray) {
        int n = 0;
        for (int i = 0; i < selected.size() && i < selectedArray.length; i++) {
            selectedArray[i] = selected.get(i);
            if (selected.get(i)) n++;
        }
        return n;
    }

    public void setSelectedFlags(boolean[] selectedArray) {
        if (type == EXCLUSIVE) {
            int first = -1;
            for (int i = 0; i < selected.size(); i++) {
                if (i < selectedArray.length && selectedArray[i] && first < 0) first = i;
                selected.set(i, Boolean.FALSE);
            }
            if (first >= 0) selected.set(first, Boolean.TRUE);
        } else {
            for (int i = 0; i < selected.size(); i++) {
                selected.set(i, i < selectedArray.length && selectedArray[i]);
            }
        }
        Display.refresh();
    }

    public int size() {
        return strings.size();
    }

    public String getString(int elementNum) {
        return strings.get(elementNum);
    }

    public Image getImage(int elementNum) {
        return images.get(elementNum);
    }

    public int getFitPolicy() {
        return TEXT_WRAP_DEFAULT;
    }

    public void setFitPolicy(int p) { /* no usado */ }

    public Font getFont(int i) {
        return Font.getDefaultFont();
    }

    public void setFont(int i, Font f) { /* no usado */ }

    public int getType() {
        return type;
    }

    // ---- render / interacción ----

    @Override
    boolean activate() {
        // FIRE alterna la selección del elemento con cursor
        Form f = owner();
        if (f != null) {
            int idx = f.choiceCursor(this);
            if (idx >= 0 && idx < strings.size()) {
                setSelectedIndex(idx, !selected.get(idx));
                f.fireItemChanged(this);
            }
        }
        return true;
    }

    @Override
    int measureHeight(Font labelFont, Font textFont, int width) {
        int h = 0;
        if (getLabel() != null && !getLabel().isEmpty()) h += labelFont.getHeight() + 1;
        h += strings.size() * (textFont.getHeight() + 7);
        return h + 3;
    }

    @Override
    void paint(Graphics g, int x, int y, int w, boolean focused, boolean pressed) {
        Font labelFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        Font textFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_MEDIUM);
        int cy = y + 2;
        if (getLabel() != null && !getLabel().isEmpty()) {
            g.setColor(0x444444);
            g.setFont(labelFont);
            g.drawString(getLabel(), x + 3, cy + labelFont.getBaselinePosition(), Graphics.LEFT | Graphics.BASELINE);
            cy += labelFont.getHeight() + 1;
        }
        Form f = owner();
        int cursor = f != null ? f.choiceCursor(this) : -1;
        for (int i = 0; i < strings.size(); i++) {
            int rowY = cy + i * (textFont.getHeight() + 7);
            boolean rowSel = focused && i == cursor;
            if (rowSel) {
                g.setColor(0xDDE7F5);
                g.fillRect(x + 2, rowY, w - 6, textFont.getHeight() + 6);
            }
            int by = rowY + 4;
            if (type == MULTIPLE) {
                g.setColor(0xFFFFFF);
                g.fillRect(x + 6, by, 10, 10);
                g.setColor(0x000000);
                g.drawRect(x + 6, by, 10, 10);
                if (selected.get(i)) {
                    g.setColor(0x0055AA);
                    g.fillRect(x + 8, by + 2, 7, 7);
                }
            } else {
                g.setColor(0xFFFFFF);
                g.fillArc(x + 6, by, 10, 10, 0, 360);
                g.setColor(0x000000);
                g.drawArc(x + 6, by, 10, 10, 0, 360);
                if (selected.get(i)) {
                    g.setColor(0x0055AA);
                    g.fillArc(x + 9, by + 3, 5, 5, 0, 360);
                }
            }
            g.setColor(0x000000);
            g.setFont(textFont);
            g.drawString(strings.get(i), x + 22, rowY + textFont.getBaselinePosition(),
                    Graphics.LEFT | Graphics.BASELINE);
        }
    }
}
