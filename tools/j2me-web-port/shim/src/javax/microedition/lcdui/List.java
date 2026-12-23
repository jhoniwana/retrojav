package javax.microedition.lcdui;

import java.util.ArrayList;

/**
 * List MIDP: pantalla de selección simple/múltiple con imágenes y fuentes.
 */
public class List extends Screen implements Choice {

    public static final Command SELECT_COMMAND = new Command("Select", Command.SCREEN, 0);

    private final int type;
    private final java.util.List<String> strings = new ArrayList<>();
    private final java.util.List<Image> images = new ArrayList<>();
    private final java.util.List<Boolean> selected = new ArrayList<>();
    private final java.util.List<Font> fonts = new ArrayList<>();
    private int fitPolicy = TEXT_WRAP_DEFAULT;
    private int topIndex = 0;

    public List(String title, int listType) {
        super(title);
        if (listType != EXCLUSIVE && listType != MULTIPLE && listType != IMPLICIT) {
            throw new IllegalArgumentException();
        }
        this.type = listType;
    }

    public List(String title, int listType, String[] stringElements, Image[] imageElements) {
        this(title, listType);
        if (stringElements == null) throw new NullPointerException();
        int n = stringElements.length;
        for (int i = 0; i < n; i++) {
            strings.add(stringElements[i] == null ? "" : stringElements[i]);
            images.add(imageElements != null && i < imageElements.length ? imageElements[i] : null);
            selected.add(Boolean.FALSE);
            fonts.add(null);
        }
        if (type == EXCLUSIVE && n > 0) selected.set(0, Boolean.TRUE);
        normalizeSelection();
    }

    private void normalizeSelection() {
        if (type == EXCLUSIVE) {
            boolean any = false;
            for (int i = 0; i < selected.size(); i++) {
                if (selected.get(i)) {
                    if (any) selected.set(i, Boolean.FALSE);
                    else any = true;
                }
            }
            if (!any && !selected.isEmpty()) {
                int idx = Math.max(0, Math.min(focusIndex, selected.size() - 1));
                selected.set(idx, Boolean.TRUE);
            }
        }
    }

    // ---- Choice ----

    public int append(String stringPart, Image imagePart) {
        strings.add(stringPart == null ? "" : stringPart);
        images.add(imagePart);
        selected.add(Boolean.FALSE);
        fonts.add(null);
        if (type == EXCLUSIVE && selected.size() == 1) selected.set(0, Boolean.TRUE);
        Display.refresh();
        return strings.size() - 1;
    }

    public void insert(int elementNum, String stringPart, Image imagePart) {
        if (elementNum < 0 || elementNum > strings.size()) throw new IndexOutOfBoundsException();
        strings.add(elementNum, stringPart == null ? "" : stringPart);
        images.add(elementNum, imagePart);
        selected.add(elementNum, Boolean.FALSE);
        fonts.add(elementNum, null);
        normalizeSelection();
        Display.refresh();
    }

    public void delete(int elementNum) {
        checkIndex(elementNum);
        strings.remove(elementNum);
        images.remove(elementNum);
        selected.remove(elementNum);
        fonts.remove(elementNum);
        if (type == EXCLUSIVE && selected.size() > 0 && getSelectedIndex() < 0) {
            selected.set(Math.min(elementNum, selected.size() - 1), Boolean.TRUE);
        }
        if (focusIndex >= strings.size()) focusIndex = strings.size() - 1;
        Display.refresh();
    }

    public void deleteAll() {
        strings.clear();
        images.clear();
        selected.clear();
        fonts.clear();
        focusIndex = -1;
        Display.refresh();
    }

    public void set(int elementNum, String stringPart, Image imagePart) {
        checkIndex(elementNum);
        strings.set(elementNum, stringPart == null ? "" : stringPart);
        images.set(elementNum, imagePart);
        Display.refresh();
    }

    public boolean isSelected(int elementNum) {
        checkIndex(elementNum);
        return selected.get(elementNum);
    }

    public int getSelectedIndex() {
        for (int i = 0; i < selected.size(); i++) {
            if (selected.get(i)) return i;
        }
        return -1;
    }

    public void setSelectedIndex(int elementNum, boolean sel) {
        if (type == IMPLICIT) throw new IllegalStateException();
        if (type == EXCLUSIVE && sel) {
            for (int i = 0; i < selected.size(); i++) selected.set(i, i == elementNum);
            if (elementNum >= 0) focusIndex = elementNum;
        } else if (elementNum >= 0 && elementNum < selected.size()) {
            selected.set(elementNum, sel);
        }
        Display.refresh();
    }

    public void setSelectedIndex(int elementNum, boolean sel, boolean notifyCommand) {
        setSelectedIndex(elementNum, sel);
    }

    public int getSelectedFlags(boolean[] selectedArrayReturn) {
        int n = 0;
        for (int i = 0; i < selectedArrayReturn.length; i++) {
            boolean v = i < selected.size() && selected.get(i);
            selectedArrayReturn[i] = v;
            if (v) n++;
        }
        return n;
    }

    public void setSelectedFlags(boolean[] selectedArray) {
        if (type == IMPLICIT) throw new IllegalStateException();
        for (int i = 0; i < selected.size(); i++) {
            boolean v = i < selectedArray.length && selectedArray[i];
            selected.set(i, v);
            if (type == EXCLUSIVE && v) {
                for (int j = 0; j < selected.size(); j++) {
                    if (j != i) selected.set(j, Boolean.FALSE);
                }
            }
        }
        Display.refresh();
    }

    public int size() {
        return strings.size();
    }

    public String getString(int elementNum) {
        checkIndex(elementNum);
        return strings.get(elementNum);
    }

    public Image getImage(int elementNum) {
        checkIndex(elementNum);
        return images.get(elementNum);
    }

    public int getFitPolicy() {
        return fitPolicy;
    }

    public void setFitPolicy(int fitPolicy) {
        this.fitPolicy = fitPolicy;
    }

    public Font getFont(int elementNum) {
        checkIndex(elementNum);
        return fonts.get(elementNum) == null ? Font.getDefaultFont() : fonts.get(elementNum);
    }

    public void setFont(int elementNum, Font font) {
        checkIndex(elementNum);
        fonts.set(elementNum, font);
        Display.refresh();
    }

    public void setSelectCommand(Command command) {
        addCommand(command);
    }

    public void setFitPolicy(boolean wrap) {
        // legacy overload if bytecode references it
        this.fitPolicy = wrap ? TEXT_WRAP_ON : TEXT_WRAP_OFF;
    }

    private void checkIndex(int i) {
        if (i < 0 || i >= strings.size()) throw new IndexOutOfBoundsException();
    }

    // ---- input ----

    @Override
    protected boolean onKeyPressed(int keyCode) {
        if (strings.isEmpty()) return true;
        int n = strings.size();
        if (focusIndex < 0) focusIndex = 0;
        if (keyCode == Canvas.KEY_UP) {
            focusIndex = Math.max(0, focusIndex - 1);
            if (type != MULTIPLE) setSelectedFocus();
            Display.refresh();
            return true;
        }
        if (keyCode == Canvas.KEY_DOWN) {
            focusIndex = Math.min(n - 1, focusIndex + 1);
            if (type != MULTIPLE) setSelectedFocus();
            Display.refresh();
            return true;
        }
        if (keyCode == Canvas.KEY_FIRE || keyCode == 10 || keyCode == 13) {
            if (type == MULTIPLE) {
                selected.set(focusIndex, !selected.get(focusIndex));
            } else {
                setSelectedFocus();
            }
            Display.refresh();
            return true;
        }
        return false;
    }

    private void setSelectedFocus() {
        if (type == IMPLICIT) {
            // implicit list: selectedIndex tracks focus
            for (int i = 0; i < selected.size(); i++) selected.set(i, i == focusIndex);
        } else if (type == EXCLUSIVE) {
            for (int i = 0; i < selected.size(); i++) selected.set(i, i == focusIndex);
        } else {
            selected.set(focusIndex, Boolean.TRUE);
            Display.refresh();
        }
    }

    // ---- render ----

    @Override
    protected void renderTo(int screenSurf) {
        Graphics g = new Graphics(screenSurf, Display.SCREEN_WIDTH, Display.SCREEN_HEIGHT);
        Display.drawChrome(screenSurf, this, null);
        int top = Display.CHROME_TITLE_H;
        int cw = Display.SCREEN_WIDTH;
        int ch = Display.SCREEN_HEIGHT - top - Display.CHROME_SOFT_H;
        g.setClip(0, top, cw, ch);
        g.setColor(0xF4F8FF);
        g.fillRect(0, top, cw, ch);

        Font f = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_MEDIUM);
        int rowH = Math.max(20, f.getHeight() + 6);
        if (strings.isEmpty()) {
            g.setClip(0, 0, Display.SCREEN_WIDTH, Display.SCREEN_HEIGHT);
            Display.drawChromeSoftBarOnly(screenSurf, this);
            return;
        }
        if (focusIndex >= 0) {
            int visible = Math.max(1, ch / rowH);
            if (focusIndex < topIndex) topIndex = focusIndex;
            if (focusIndex >= topIndex + visible) topIndex = focusIndex - visible + 1;
        }
        int y = top + 1;
        for (int i = topIndex; i < strings.size(); i++) {
            if (y >= top + ch) break;
            boolean focus = i == focusIndex;
            if (focus) {
                g.setColor(0xC5E7FF);
                g.fillRect(1, y, cw - 2, rowH);
                g.setColor(0x0072BD);
                g.drawRect(1, y, cw - 2, rowH - 1);
            }
            int tx = 8;
            Image im = images.get(i);
            if (im != null) {
                g.drawImage(im, tx, y + (rowH - im.getHeight()) / 2, Graphics.LEFT | Graphics.TOP);
                tx += im.getWidth() + 6;
            }
            Font rowFont = fonts.get(i) != null ? fonts.get(i) : f;
            g.setFont(rowFont);
            // selection marker
            int mark = 0;
            if (type == MULTIPLE && selected.get(i)) mark = 1;
            if (type == EXCLUSIVE && selected.get(i)) mark = 2;
            if (type == IMPLICIT && i == focusIndex) mark = 2;
            if (mark == 1) {
                g.setColor(0x1D2A5F);
                g.fillRect(tx, y + rowH / 2 - 1, 6, 6);
                tx += 10;
            } else if (mark == 2) {
                g.setColor(0x1D2A5F);
                g.fillRect(tx + 1, y + rowH / 2 - 3, 5, 5);
                tx += 10;
            }
            g.setColor(0x1D2A5F);
            String label = strings.get(i);
            int maxW = cw - tx - 6;
            while (label.length() > 1 && rowFont.stringWidth(label) > maxW) {
                label = label.substring(0, label.length() - 2) + "…";
            }
            g.drawString(label, tx, y + (rowH - rowFont.getHeight()) / 2,
                    Graphics.LEFT | Graphics.TOP);
            y += rowH + 1;
        }
        g.setClip(0, 0, Display.SCREEN_WIDTH, Display.SCREEN_HEIGHT);
        Display.drawChromeSoftBarOnly(screenSurf, this);
    }
}
