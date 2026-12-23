package javax.microedition.lcdui;

/**
 * AlertType MIDP: tipos estándar de alertas y sonido asociado.
 */
public class AlertType {

    public static final AlertType INFO = new AlertType(0);
    public static final AlertType WARNING = new AlertType(1);
    public static final AlertType ERROR = new AlertType(2);
    public static final AlertType ALARM = new AlertType(3);
    public static final AlertType CONFIRMATION = new AlertType(4);

    private final int type;

    private AlertType(int type) {
        this.type = type;
    }

    int code() {
        return type;
    }

    public boolean playSound(Display display) {
        return false;
    }
}
