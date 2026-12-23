package javax.microedition.lcdui;

import java.util.Vector;
import javax.microedition.midlet.MIDlet;
import quant.Main;
import quant.Ui;

public class Display {
    public static final int LIST_ELEMENT = 1;
    public static final int CHOICE_GROUP_ELEMENT = 2;
    public static final int ALERT = 3;
    public static final int COLOR_BACKGROUND = 0;
    public static final int COLOR_FOREGROUND = 1;
    public static final int COLOR_HIGHLIGHTED_BACKGROUND = 2;
    public static final int COLOR_HIGHLIGHTED_FOREGROUND = 3;
    public static final int COLOR_BORDER = 4;
    public static final int COLOR_HIGHLIGHTED_BORDER = 5;

    /* Event types shared with the page. */
    static final int KEY_DOWN = 1, KEY_UP = 2, KEY_REPEAT = 3, POINTER_DOWN = 4, POINTER_MOVE = 5,
            POINTER_UP = 6, PAINT = 7, COMMAND = 8, SERIAL = 9, ITEM = 10, SWITCH = 12, REBUILD = 14,
            ALERT_DONE = 15;

    static final Display ONE = new Display();
    private final Vector serial = new Vector();
    private Displayable current;
    private Displayable shown;

    private Display() {
    }

    public static Display getDisplay(MIDlet m) {
        if (m == null) throw new NullPointerException();
        return ONE;
    }

    public Displayable getCurrent() {
        return current;
    }

    public void setCurrent(Displayable d) {
        /* null only asks to go to the background */
        if (d == null) return;
        if (d instanceof Alert && current != d) ((Alert) d).next = current instanceof Alert ? ((Alert) current).next : current;
        current = d;
        Main.post(SWITCH);
    }

    public void setCurrent(Alert a, Displayable next) {
        if (a == null || next == null) throw new NullPointerException();
        if (next instanceof Alert) throw new IllegalArgumentException();
        a.next = next;
        current = a;
        Main.post(SWITCH);
    }

    public void setCurrentItem(Item item) {
        if (item.form != null) setCurrent(item.form);
    }

    public void callSerially(Runnable r) {
        serial.addElement(r);
        Main.post(SERIAL);
    }

    public boolean vibrate(int ms) {
        return Ui.vibrate(ms);
    }

    public boolean flashBacklight(int ms) {
        return false;
    }

    public boolean isColor() {
        return true;
    }

    public int numColors() {
        return 1 << 24;
    }

    public int numAlphaLevels() {
        return 256;
    }

    public int getColor(int kind) {
        return kind == COLOR_BACKGROUND || kind == COLOR_HIGHLIGHTED_FOREGROUND ? 0xffffff
                : kind == COLOR_HIGHLIGHTED_BACKGROUND ? 0x0a84ff : 0;
    }

    public int getBorderStyle(boolean highlighted) {
        return Graphics.SOLID;
    }

    public int getBestImageWidth(int kind) {
        return 16;
    }

    public int getBestImageHeight(int kind) {
        return 16;
    }

    public void $event(int type) {
        if (type == SWITCH) {
            Displayable was = shown;
            shown = current;
            if (was != shown && was instanceof Canvas) ((Canvas) was).hideNotify();
            if (shown != null) shown.show(was != shown);
        } else if (type == SERIAL) {
            /* Only what was queued before now: a run may queue itself again. */
            for (int n = serial.size(); n > 0; n--) {
                Runnable r = (Runnable) serial.elementAt(0);
                serial.removeElementAt(0);
                r.run();
            }
        } else if (shown != null && shown == current) {
            shown.event(type, Main.arg(0), Main.arg(1));
        }
    }
}
