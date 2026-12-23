package javax.microedition.media.control;

import javax.microedition.media.Control;

/**
 * Control de secuencias de tonos MMAPI.
 */
public interface ToneControl extends Control {
    byte BLOCK_START = 0;
    byte BLOCK_END = -1;
    byte PLAY_BLOCK = 1;
    byte REPEAT = 2;
    byte SET_VOLUME = 3;
    byte SILENCE = 4;
    byte VERSION = 5;
    byte TEMPO = 6;
    byte RESOLUTION = 8;

    byte C4 = 60;
    byte A4 = 69;
    byte A3 = 57;
    byte A2 = 45;

    void setSequence(byte[] sequence);

    void setSequence(byte[] sequence, int offset, int length);
}
