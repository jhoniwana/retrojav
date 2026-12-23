package javax.microedition.lcdui;

/**
 * Alert MIDP: aviso a pantalla con auto-descarte por timeout.
 */
public class Alert extends Screen {

    public static final long FOREVER = -2;
    public static final int INFO = 0;
    public static final int WARNING = 1;
    public static final int ERROR = 2;
    public static final int ALARM = 3;
    public static final int CONFIRMATION = 4;

    private String text = "";
    private long timeout = getDefaultTimeout();
    private int type = INFO;
    private Image image;

    private long armedAt;
    private Display ownerDisplay;
    private boolean dismissed;

    public Alert(String title) {
        super(title);
    }

    public Alert(String title, String alertText, Image alertImage, int alertType) {
        super(title);
        this.text = alertText == null ? "" : alertText;
        this.image = alertImage;
        this.type = alertType;
    }

    public Alert(String title, String alertText, Image alertImage, AlertType alertType) {
        this(title, alertText, alertImage, alertType == null ? INFO : alertType.code());
    }

    public void setString(String s) {
        this.text = s == null ? "" : s;
        Display.refresh();
    }

    public String getString() {
        return text;
    }

    public long getDefaultTimeout() {
        return 4000;
    }

    public void setTimeout(long t) {
        this.timeout = t;
    }

    /** Sobrecarga usada por el bytecode del juego (setTimeout(int)). */
    public void setTimeout(int t) {
        this.timeout = t;
    }

    public long getTimeout() {
        return timeout;
    }

    public void setType(int t) {
        this.type = t;
    }

    public void setType(AlertType t) {
        this.type = t == null ? INFO : t.code();
    }

    public AlertType getType() {
        switch (type) {
            case WARNING: return AlertType.WARNING;
            case ERROR: return AlertType.ERROR;
            case ALARM: return AlertType.ALARM;
            case CONFIRMATION: return AlertType.CONFIRMATION;
            default: return AlertType.INFO;
        }
    }

    public int getTypeCode() {
        return type;
    }

    public void setImage(Image img) {
        this.image = img;
    }

    public Image getImage() {
        return image;
    }

    // ---- ciclo ----

    void arm(Display d) {
        this.ownerDisplay = d;
        this.armedAt = System.currentTimeMillis();
        this.dismissed = false;
        if (timeout > 0 && timeout != FOREVER) {
            Thread kicker = new Thread(this::timeoutWatch, "Alert-Timeout");
            kicker.setDaemon(true);
            kicker.start();
        }
    }

    private void timeoutWatch() {
        try {
            Thread.sleep(Math.max(1, timeout));
        } catch (InterruptedException e) {
            return;
        }
        Display d = ownerDisplay;
        if (d != null && !dismissed) d.dismissAlert(this);
    }

    // ---- input ----

    @Override
    protected boolean onKeyPressed(int keyCode) {
        if (keyCode == Canvas.KEY_FIRE || keyCode == Canvas.KEY_SOFT_LEFT
                || keyCode == Canvas.KEY_SOFT_RIGHT || keyCode == Canvas.KEY_UP
                || keyCode == Canvas.KEY_DOWN) {
            dismissed = true;
            if (ownerDisplay != null) ownerDisplay.dismissAlert(this);
            return true;
        }
        return false;
    }

    // ---- render ----

    @Override
    protected void renderTo(int screenSurf) {
        Graphics g = new Graphics(screenSurf, Display.SCREEN_WIDTH, Display.SCREEN_HEIGHT);
        Display.drawChrome(screenSurf, this, null);
        int cy = Display.CHROME_TITLE_H;
        int cw = Display.SCREEN_WIDTH;
        int ch = Display.SCREEN_HEIGHT - Display.CHROME_TITLE_H - Display.CHROME_SOFT_H;
        g.setClip(0, cy, cw, ch);
        g.setColor(0xEDEDED);
        g.fillRect(0, cy, cw, ch);
        // icono según tipo
        int iconX = 12;
        int iconY = cy + 14;
        int iconColor = type == ERROR ? 0xB00000
                : type == WARNING || type == ALARM ? 0xB06000
                : 0x0055AA;
        g.setColor(iconColor);
        g.fillArc(iconX, iconY, 28, 28, 0, 360);
        g.setColor(0xFFFFFF);
        Font big = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_LARGE);
        g.setFont(big);
        String glyph = type == INFO || type == CONFIRMATION ? "i" : "!";
        int gw = big.stringWidth(glyph);
        g.drawString(glyph, iconX + 14 - gw / 2, iconY + 14, Graphics.HCENTER | Graphics.VCENTER);
        // texto
        g.setColor(0x000000);
        Font textFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_MEDIUM);
        g.setFont(textFont);
        String[] lines = StringItem.lines(textFont, text, cw - 70);
        int ty = cy + 22 + textFont.getBaselinePosition();
        for (String line : lines) {
            g.drawString(line, 52, ty, Graphics.LEFT | Graphics.BASELINE);
            ty += textFont.getHeight() + 3;
        }
        g.setClip(0, 0, Display.SCREEN_WIDTH, Display.SCREEN_HEIGHT);
        Display.drawChromeSoftBarOnly(screenSurf, this);
    }
}
