package javax.microedition.media.control;

import javax.microedition.media.Control;

/**
 * Control MIDI MMAPI (secuencias / cambio de programas).
 */
public interface MIDIControl extends Control {
    boolean isBankQuerySupported();

    int[] getBankList(boolean custom);

    int getProgram(int bank, int program, int channel);

    int[] getProgramList(int bank);

    String getProgramName(int bank, int program, int channel);

    String getKeyName(int bank, int program, int key);

    void sendKey(int key, int channel);

    void sendControlChange(int control, int value, int channel);

    void sendProgramChange(int bank, int program, int channel);

    int getChannelVolume(int channel);

    void setChannelVolume(int channel, int volume);

    int[] getChannelVolumes();

    void setProgram(int bank, int program, int channel);
}
