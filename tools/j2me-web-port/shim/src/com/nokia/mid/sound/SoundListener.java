package com.nokia.mid.sound;

/**
 * Listener del Nokia Sound API.
 */
public interface SoundListener {
    void soundStateChanged(Sound sound, int event, int numOfLoops);
}
