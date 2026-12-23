package javax.microedition.lcdui;

/**
 * Ticker (cinta deslizante). No lo usa el juego pero forma parte de la API.
 */
public class Ticker {

    private String text;

    public Ticker(String s) {
        setText(s);
    }

    public String getString() {
        return text;
    }

    public void setString(String s) {
        this.text = s == null ? "" : s;
    }

    public void setText(String s) {
        setString(s);
    }
}
