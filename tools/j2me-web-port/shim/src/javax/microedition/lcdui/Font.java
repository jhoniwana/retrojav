package javax.microedition.lcdui;

import collider.web.Canvas2D;
import java.util.HashMap;
import java.util.Map;

/**
 * Font MIDP implementada sobre métricas de Canvas 2D (css + measureText).
 * El juego casi no usa la fuente del sistema (dibuja sus bitmap-fonts),
 * pero alimenta los Form/Alert del arranque.
 */
public class Font {

    public static final int STYLE_PLAIN = 0;
    public static final int STYLE_BOLD = 1;
    public static final int STYLE_ITALIC = 2;
    public static final int STYLE_UNDERLINED = 4;

    public static final int SIZE_SMALL = 8;
    public static final int SIZE_MEDIUM = 0;
    public static final int SIZE_LARGE = 16;

    public static final int FACE_SYSTEM = 0;
    public static final int FACE_MONOSPACE = 32;
    public static final int FACE_PROPORTIONAL = 64;

    static final int FONT_SMALL_PX = 11;
    static final int FONT_MEDIUM_PX = 14;
    static final int FONT_LARGE_PX = 18;

    private static final Map<Integer, Font> CACHE = new HashMap<>();

    private final int face, style, size;
    private final String css;
    private final int height;
    private final int ascent;

    Font(int face, int style, int size) {
        this.face = face;
        this.style = style;
        this.size = size;
        int px = size == SIZE_SMALL ? FONT_SMALL_PX
                : size == SIZE_LARGE ? FONT_LARGE_PX : FONT_MEDIUM_PX;
        String family = face == FACE_MONOSPACE ? "monospace" : "sans-serif";
        StringBuilder sb = new StringBuilder();
        if ((style & STYLE_BOLD) != 0) sb.append("bold ");
        if ((style & STYLE_ITALIC) != 0) sb.append("italic ");
        sb.append(px).append("px ").append(family);
        this.css = sb.toString();
        int a = 0;
        int d = 0;
        try {
            a = (int) Math.ceil(Canvas2D.fontAscent(css));
            d = (int) Math.ceil(Canvas2D.fontDescent(css));
        } catch (Throwable ignore) {
            a = px;
            d = Math.max(2, px / 4);
        }
        if (a <= 0) a = px;
        if (d <= 0) d = 3;
        this.ascent = a;
        this.height = a + d;
    }

    public static Font getDefaultFont() {
        return getFont(FACE_SYSTEM, STYLE_PLAIN, SIZE_MEDIUM);
    }

    public static Font getFont(int face, int style, int size) {
        int key = ((face & 0xFF) << 16) | ((style & 0xFF) << 8) | (size & 0xFF);
        Font f = CACHE.get(key);
        if (f == null) {
            f = new Font(face, style, size);
            CACHE.put(key, f);
        }
        return f;
    }

    public int getFace() {
        return face;
    }

    public int getStyle() {
        return style;
    }

    public int getSize() {
        return size;
    }

    public int getHeight() {
        return height;
    }

    public int getBaselinePosition() {
        return ascent;
    }

    public int charWidth(char ch) {
        return stringWidth(String.valueOf(ch));
    }

    public int charsWidth(char[] ch, int offset, int len) {
        return stringWidth(new String(ch, offset, len));
    }

    public int stringWidth(String s) {
        if (s == null || s.isEmpty()) return 0;
        return (int) Math.ceil(Canvas2D.measureText(css, s));
    }

    public int substringWidth(String s, int offset, int len) {
        if (s == null) return 0;
        return stringWidth(s.substring(offset, offset + len));
    }

    public boolean isBold() {
        return (style & STYLE_BOLD) != 0;
    }

    public boolean isItalic() {
        return (style & STYLE_ITALIC) != 0;
    }

    public boolean isUnderlined() {
        return (style & STYLE_UNDERLINED) != 0;
    }

    // ---- uso interno ----

    String css() {
        return css;
    }

    int px() {
        return size == SIZE_SMALL ? FONT_SMALL_PX
                : size == SIZE_LARGE ? FONT_LARGE_PX : FONT_MEDIUM_PX;
    }
}
