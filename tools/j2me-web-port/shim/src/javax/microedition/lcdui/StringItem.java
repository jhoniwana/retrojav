package javax.microedition.lcdui;

import java.util.ArrayList;
import java.util.List;

/**
 * StringItem: texto estático en un Form.
 */
public class StringItem extends Item {

    private String text;
    private int appearance;

    public StringItem(String label, String text) {
        this(label, text, Item.LAYOUT_DEFAULT);
    }

    public StringItem(String label, String text, int appearance) {
        super(label);
        this.text = text == null ? "" : text;
        this.appearance = appearance;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text == null ? "" : text;
        Display.refresh();
    }

    public int getAppearanceMode() {
        return appearance;
    }

    // ---- render ----

    @Override
    int measureHeight(Font labelFont, Font textFont, int width) {
        int h = 0;
        if (getLabel() != null && !getLabel().isEmpty()) h += labelFont.getHeight() + 2;
        h += lines(textFont, text, width).length * (textFont.getHeight() + 3);
        return h + 6;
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
            cy += labelFont.getHeight() + 2;
        }
        g.setFont(textFont);
        g.setColor(0x000000);
        for (String line : lines(textFont, text, w - 8)) {
            g.drawString(line, x + 5, cy + 10, Graphics.LEFT | Graphics.BASELINE);
            cy += textFont.getHeight() + 3;
        }
    }

    static String[] lines(Font f, String text, int maxW) {
        if (text == null || text.isEmpty()) return new String[]{""};
        List<String> out = new ArrayList<>();
        for (String para : split(text, '\n')) {
            String line = "";
            for (String word : split(para, ' ')) {
                String candidate = line.length() == 0 ? word : line + " " + word;
                if (f.stringWidth(candidate) <= maxW) {
                    line = candidate;
                } else {
                    if (line.length() > 0) out.add(line);
                    line = word;
                }
            }
            out.add(line);
        }
        return out.toArray(new String[0]);
    }

    private static String[] split(String s, char sep) {
        List<String> out = new ArrayList<>();
        int start = 0;
        for (int i = 0; i <= s.length(); i++) {
            if (i == s.length() || s.charAt(i) == sep) {
                out.add(s.substring(start, i));
                start = i + 1;
            }
        }
        return out.toArray(new String[0]);
    }
}
