package com.nokia.mid.sound;

/**
 * Nokia Sound API: carga y reproduce sonidos (sin efecto real en el port,
 * evita fallos de juegos que dependen de la clase).
 */
public class Sound {

    public static final int FORMAT_TONE = 1;
    public static final int FORMAT_WAV = 5;
    public static final int SOUND_STATE_IDLE = 0;
    public static final int SOUND_STATE_PLAYING = 1;
    public static final int SOUND_STATE_STOPPED = 2;

    private int state = SOUND_STATE_IDLE;
    private int volume = 100;
    private int loopCount = 1;
    private long duration = 0;

    public Sound(byte[] data, int format) {
        if (data == null) throw new NullPointerException();
        this.duration = Math.min(3000, data.length * 2);
    }

    public Sound(int freq, int duration) {
        this.duration = duration;
    }

    public void load(int soundData, int format) {
    }

    public void play(int loopCount) {
        this.loopCount = loopCount;
        this.state = SOUND_STATE_PLAYING;
    }

    public void stop() {
        this.state = SOUND_STATE_STOPPED;
    }

    public void release() {
        this.state = SOUND_STATE_IDLE;
    }

    public int getState() {
        return state;
    }

    public int getDuration() {
        return (int) duration;
    }

    public void setVolume(int volume) {
        this.volume = volume;
    }

    public int getVolume() {
        return volume;
    }

    public int getLoopCount() {
        return loopCount;
    }

    public void setGain(int gain) {
        this.volume = gain;
    }

    public int getGain() {
        return volume;
    }

    public void addSoundListener(SoundListener listener) {
    }

    public void removeSoundListener(SoundListener listener) {
    }
}
