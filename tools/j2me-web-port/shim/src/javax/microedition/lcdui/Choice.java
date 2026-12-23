package javax.microedition.lcdui;

/**
 * Interfaz Choice (compartida por ChoiceGroup y List).
 */
public interface Choice {
    int EXCLUSIVE = 1;
    int MULTIPLE = 2;
    int IMPLICIT = 3;
    int POPUP = 4;

    int TEXT_WRAP_DEFAULT = 0;
    int TEXT_WRAP_ON = 1;
    int TEXT_WRAP_OFF = 2;

    int append(String stringPart, Image imagePart);
    void insert(int elementNum, String stringPart, Image imagePart);
    void delete(int elementNum);
    void deleteAll();
    void set(int elementNum, String stringPart, Image imagePart);
    boolean isSelected(int elementNum);
    int getSelectedIndex();
    void setSelectedIndex(int elementNum, boolean sel);
    int getSelectedFlags(boolean[] selectedArrayReturn);
    void setSelectedFlags(boolean[] selectedArray);
    void setSelectedIndex(int elementNum, boolean sel, boolean notifyCommand);
    int size();
    String getString(int elementNum);
    Image getImage(int elementNum);
    int getFitPolicy();
    void setFitPolicy(int fitPolicy);
    javax.microedition.lcdui.Font getFont(int elementNum);
    void setFont(int elementNum, javax.microedition.lcdui.Font font);
}
