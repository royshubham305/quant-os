package quant;

import javax.microedition.lcdui.Display;
import javax.microedition.midlet.MIDlet;

/** Starts a MIDlet and then delivers the phone's events, one at a time. */
public final class Main {
    public static final int CLOSE = 0;

    private Main() {
    }

    /** Waits for the next event and returns its type; see Display.$event. */
    private static native int next();

    public static native int arg(int i);

    public static native String text();

    /** Queues an event of the given type, unless the same one is waiting. */
    public static native void post(int type);

    public static native void exit();

    private static native void failed(String what);

    static void main(String name) {
        MIDlet midlet;
        try {
            midlet = (MIDlet) Class.forName(name).newInstance();
            midlet.$start();
        } catch (Throwable t) {
            t.printStackTrace();
            failed(t.toString());
            return;
        }
        while (true) {
            int type = next();
            try {
                if (type == CLOSE) {
                    midlet.$destroy();
                    exit();
                    return;
                }
                Display.getDisplay(midlet).$event(type);
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }
    }
}
