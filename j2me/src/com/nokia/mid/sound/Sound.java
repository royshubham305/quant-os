package com.nokia.mid.sound;

import javax.microedition.media.Manager;
import javax.microedition.media.MediaException;

/** Nokia's older sound class. Single tones play; its ringtone format is silent. */
public class Sound {
    public static final int FORMAT_TONE = 1;
    public static final int FORMAT_WAV = 5;
    public static final int SOUND_PLAYING = 0;
    public static final int SOUND_STOPPED = 1;
    public static final int SOUND_UNINITIALIZED = 3;
    private int freq;
    private long ms;
    private int gain = 255;
    private int state = SOUND_STOPPED;

    public Sound(byte[] data, int type) {
    }

    public Sound(int freq, long ms) {
        init(freq, ms);
    }

    public void init(byte[] data, int type) {
        freq = 0;
    }

    public void init(int freq, long ms) {
        this.freq = freq;
        this.ms = ms;
    }

    private static native int note(int freq);

    public void play(int loops) {
        if (freq <= 0) return;
        try {
            Manager.playTone(note(freq), (int) Math.max(1, ms), gain * 100 / 255);
        } catch (MediaException e) {
            /* silent */
        }
    }

    public void resume() {
    }

    public void stop() {
    }

    public void release() {
        state = SOUND_UNINITIALIZED;
    }

    public int getState() {
        return state;
    }

    public int getGain() {
        return gain;
    }

    public void setGain(int g) {
        gain = Math.max(0, Math.min(255, g));
    }

    public void setSoundListener(SoundListener l) {
    }

    public static int getConcurrentSoundCount(int type) {
        return 1;
    }

    public static int[] getSupportedFormats() {
        return new int[] {FORMAT_TONE};
    }
}
