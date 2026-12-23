package javax.microedition.lcdui;

public class Graphics {
    public static final int HCENTER = 1;
    public static final int VCENTER = 2;
    public static final int LEFT = 4;
    public static final int RIGHT = 8;
    public static final int TOP = 16;
    public static final int BOTTOM = 32;
    public static final int BASELINE = 64;
    public static final int SOLID = 0;
    public static final int DOTTED = 1;

    private Font font = Font.getDefaultFont();
    private int stroke;
    private final Image target;

    Graphics(Image target) {
        this.target = target;
        open(target);
    }

    private native void open(Image target);

    public Image $target() {
        return target;
    }

    public native void translate(int x, int y);

    public native int getTranslateX();

    public native int getTranslateY();

    public native void setColor(int rgb);

    public void setColor(int r, int g, int b) {
        if ((r | g | b) >> 8 != 0) throw new IllegalArgumentException();
        setColor(r << 16 | g << 8 | b);
    }

    /** Nokia's DirectGraphics also has transparent colours. */
    public native void $argb(int argb);

    public void setGrayScale(int v) {
        setColor(v, v, v);
    }

    public native int getColor();

    public int getRedComponent() {
        return getColor() >> 16 & 0xff;
    }

    public int getGreenComponent() {
        return getColor() >> 8 & 0xff;
    }

    public int getBlueComponent() {
        return getColor() & 0xff;
    }

    public int getGrayScale() {
        return (getRedComponent() * 77 + getGreenComponent() * 151 + getBlueComponent() * 28) >> 8;
    }

    public int getDisplayColor(int c) {
        return c;
    }

    public Font getFont() {
        return font;
    }

    public void setFont(Font f) {
        font = f == null ? Font.getDefaultFont() : f;
    }

    public int getStrokeStyle() {
        return stroke;
    }

    public void setStrokeStyle(int style) {
        if (style != SOLID && style != DOTTED) throw new IllegalArgumentException();
        stroke = style;
        dots(style == DOTTED);
    }

    private native void dots(boolean on);

    public native void setClip(int x, int y, int w, int h);

    public native void clipRect(int x, int y, int w, int h);

    public native int getClipX();

    public native int getClipY();

    public native int getClipWidth();

    public native int getClipHeight();

    public native void drawLine(int x1, int y1, int x2, int y2);

    public native void fillRect(int x, int y, int w, int h);

    public native void drawRect(int x, int y, int w, int h);

    public native void drawRoundRect(int x, int y, int w, int h, int aw, int ah);

    public native void fillRoundRect(int x, int y, int w, int h, int aw, int ah);

    public native void drawArc(int x, int y, int w, int h, int start, int angle);

    public native void fillArc(int x, int y, int w, int h, int start, int angle);

    public native void fillTriangle(int x1, int y1, int x2, int y2, int x3, int y3);

    public native void $polygon(int[] xs, int xAt, int[] ys, int yAt, int n, boolean fill);

    private native void text(String s, int x, int y, int anchor, Font f, int height, int base);

    public void drawString(String s, int x, int y, int anchor) {
        if (s == null) throw new NullPointerException();
        text(s, x, y, anchor, font, font.getHeight(), font.getBaselinePosition());
    }

    public void drawSubstring(String s, int off, int n, int x, int y, int anchor) {
        drawString(s.substring(off, off + n), x, y, anchor);
    }

    public void drawChar(char c, int x, int y, int anchor) {
        drawString(String.valueOf(c), x, y, anchor);
    }

    public void drawChars(char[] c, int off, int n, int x, int y, int anchor) {
        drawString(new String(c, off, n), x, y, anchor);
    }

    public void drawImage(Image i, int x, int y, int anchor) {
        drawRegion(i, 0, 0, i.getWidth(), i.getHeight(), 0, x, y, anchor);
    }

    public native void drawRegion(Image i, int sx, int sy, int w, int h, int transform, int x, int y, int anchor);

    public native void copyArea(int sx, int sy, int w, int h, int x, int y, int anchor);

    public native void drawRGB(int[] rgb, int off, int scan, int x, int y, int w, int h, boolean alpha);
}
