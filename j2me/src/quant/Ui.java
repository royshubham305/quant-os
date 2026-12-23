package quant;

import javax.microedition.lcdui.Displayable;
import javax.microedition.lcdui.Image;

/** The page draws forms, lists and dialogs as ordinary, touch-friendly HTML. */
public final class Ui {
    private Ui() {
    }

    /** kind: 0 canvas, 1 form, 2 list, 3 alert, 4 text box. */
    public static native void begin(int kind, String title, String ticker);

    public static native void text(int id, String label, String text, int look, boolean action);

    public static native void image(int id, String label, Image image, String alt, boolean action);

    public static native void field(int id, String label, String text, int max, int constraints);

    public static native void choice(int id, String label, int type, String[] texts, Image[] images, boolean[] on);

    public static native void gauge(int id, String label, boolean interactive, int max, int value);

    public static native void date(int id, String label, int mode, String value);

    public static native void end();

    public static native void commands(String[] labels, int[] types, int[] priorities);

    /** Shows a canvas's picture on the phone's screen. */
    public static native void present(Image picture);

    public static native int width();

    public static native int height();

    public static native int keyStates();

    public static native boolean vibrate(int ms);

    public static native void beep(int type);

    public static native String property(String name);
}
