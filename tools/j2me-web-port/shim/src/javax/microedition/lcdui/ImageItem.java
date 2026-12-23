package javax.microedition.lcdui;

/**
 * ImageItem MIDP: imagen con texto alternativo dentro de un Form.
 */
public class ImageItem extends Item {

    public static final int LAYOUT_DEFAULT = Item.LAYOUT_DEFAULT;
    public static final int LAYOUT_LEFT = Item.LAYOUT_LEFT;
    public static final int LAYOUT_RIGHT = Item.LAYOUT_RIGHT;
    public static final int LAYOUT_CENTER = Item.LAYOUT_CENTER;
    public static final int LAYOUT_NEWLINE_BEFORE = Item.LAYOUT_NEWLINE_BEFORE;
    public static final int LAYOUT_NEWLINE_AFTER = Item.LAYOUT_NEWLINE_AFTER;

    private Image image;
    private String altText;
    private int imgLayout;

    public ImageItem(String label, Image img, int layout, String altText) {
        super(label);
        this.image = img;
        this.imgLayout = layout;
        this.altText = altText == null ? "" : altText;
    }

    public Image getImage() {
        return image;
    }

    public void setImage(Image img) {
        this.image = img;
        Display.refresh();
    }

    public String getAltText() {
        return altText;
    }

    public void setAltText(String text) {
        this.altText = text == null ? "" : text;
        Display.refresh();
    }

    public void setLayout(int layout) {
        this.imgLayout = layout;
    }

    public int getLayout() {
        return imgLayout;
    }

    @Override
    int measureHeight(Font labelFont, Font textFont, int width) {
        int h = 0;
        if (getLabel() != null && !getLabel().isEmpty()) h += labelFont.getHeight() + 2;
        if (image != null) h += image.getHeight() + 4;
        else h += textFont.getHeight() + 4;
        return h + 4;
    }

    @Override
    void paint(Graphics g, int x, int y, int w, boolean focused, boolean pressed) {
        Font labelFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        Font textFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_MEDIUM);
        int cy = y + 2;
        if (getLabel() != null && !getLabel().isEmpty()) {
            g.setColor(0x444444);
            g.setFont(labelFont);
            g.drawString(getLabel(), x + 3, cy + labelFont.getBaselinePosition(),
                    Graphics.LEFT | Graphics.BASELINE);
            cy += labelFont.getHeight() + 2;
        }
        if (image != null) {
            int ix = x + 4;
            if ((imgLayout & LAYOUT_CENTER) != 0) ix = x + (w - image.getWidth()) / 2;
            else if ((imgLayout & LAYOUT_RIGHT) != 0) ix = x + w - image.getWidth() - 4;
            g.drawImage(image, ix, cy + 2, Graphics.LEFT | Graphics.TOP);
        } else {
            g.setColor(0x000000);
            g.setFont(textFont);
            g.drawString(altText, x + 5, cy + textFont.getBaselinePosition(),
                    Graphics.LEFT | Graphics.BASELINE);
        }
    }
}
