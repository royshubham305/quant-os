package javax.microedition.media;

import java.util.Vector;
import javax.microedition.media.control.ToneControl;
import javax.microedition.media.control.VolumeControl;

/** The only Player there is: recorded sound, MIDI or a tone sequence. */
final class Sound implements Player, VolumeControl, ToneControl {
    private final String type;
    private byte[] data;
    private final Vector listeners = new Vector();
    private int state = UNREALIZED;
    private int loops = 1;
    private int level = 100;
    private boolean muted;
    private int run;

    Sound(byte[] data, String type) {
        this.data = data;
        this.type = type;
    }

    private native void play(byte[] data, int loops, int level);

    /** Waits for the end. True when it was not stopped before that. */
    private native boolean finished();

    private native void halt();

    private native void volume(int level);

    private void check() {
        if (state == CLOSED) throw new IllegalStateException();
    }

    private void tell(String event, Object what) {
        for (int i = 0; i < listeners.size(); i++) {
            ((PlayerListener) listeners.elementAt(i)).playerUpdate(this, event, what);
        }
    }

    public void realize() throws MediaException {
        check();
        if (state < REALIZED) state = REALIZED;
    }

    public void prefetch() throws MediaException {
        check();
        if (state < PREFETCHED) state = PREFETCHED;
    }

    public synchronized void start() throws MediaException {
        check();
        if (state == STARTED) return;
        state = STARTED;
        final int mine = ++run;
        play(data == null ? new byte[0] : data, loops, muted ? 0 : level);
        tell(STARTED_EVENT, new Long(0));
        new Thread() {
            public void run() {
                if (!finished() || mine != run) return;
                state = PREFETCHED;
                tell(PlayerListener.END_OF_MEDIA, new Long(0));
            }
        }.start();
    }

    private static final String STARTED_EVENT = PlayerListener.STARTED;

    public synchronized void stop() throws MediaException {
        check();
        if (state != STARTED) return;
        run++;
        state = PREFETCHED;
        halt();
        tell(PlayerListener.STOPPED, new Long(0));
    }

    public void deallocate() {
        check();
        try {
            stop();
        } catch (MediaException e) {
            /* stop() never does */
        }
        if (state > REALIZED) state = REALIZED;
    }

    public void close() {
        if (state == CLOSED) return;
        deallocate();
        state = CLOSED;
        tell(PlayerListener.CLOSED, null);
    }

    public long setMediaTime(long t) {
        check();
        return 0;
    }

    public long getMediaTime() {
        return TIME_UNKNOWN;
    }

    public long getDuration() {
        return TIME_UNKNOWN;
    }

    public int getState() {
        return state;
    }

    public String getContentType() {
        return type;
    }

    public void setLoopCount(int n) {
        if (n == 0) throw new IllegalArgumentException();
        if (state == STARTED) throw new IllegalStateException();
        loops = n;
    }

    public void addPlayerListener(PlayerListener l) {
        if (l != null) listeners.addElement(l);
    }

    public void removePlayerListener(PlayerListener l) {
        listeners.removeElement(l);
    }

    public Control[] getControls() {
        return new Control[] {this};
    }

    public Control getControl(String name) {
        return name.endsWith("VolumeControl") || name.endsWith("ToneControl") ? this : null;
    }

    public void setSequence(byte[] s) {
        data = s;
    }

    public void setMute(boolean on) {
        muted = on;
        volume(on ? 0 : level);
    }

    public boolean isMuted() {
        return muted;
    }

    public int setLevel(int l) {
        level = Math.max(0, Math.min(100, l));
        if (!muted) volume(level);
        return level;
    }

    public int getLevel() {
        return level;
    }
}
