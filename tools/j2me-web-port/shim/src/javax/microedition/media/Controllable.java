package javax.microedition.media;

/**
 * Objeto con controles MMAPI (Player).
 */
public interface Controllable {
    Control getControl(String controlType);

    Control[] getControls();
}
