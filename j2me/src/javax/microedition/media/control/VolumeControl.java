package javax.microedition.media.control;

public interface VolumeControl extends javax.microedition.media.Control {
    void setMute(boolean on);

    boolean isMuted();

    int setLevel(int level);

    int getLevel();
}
