package javax.microedition.lcdui;

public final class Font {
    public static final int STYLE_PLAIN = 0;
    public static final int STYLE_BOLD = 1;
    public static final int STYLE_ITALIC = 2;
    public static final int STYLE_UNDERLINED = 4;
    public static final int SIZE_SMALL = 8;
    public static final int SIZE_MEDIUM = 0;
    public static final int SIZE_LARGE = 16;
    public static final int FACE_SYSTEM = 0;
    public static final int FACE_MONOSPACE = 32;
    public static final int FACE_PROPORTIONAL = 64;
    public static final int FONT_STATIC_TEXT = 0;
    public static final int FONT_INPUT_TEXT = 1;
    private static final Font DEFAULT = new Font(0, 0, 0);
    private final int face;
    private final int style;
    private final int size;

    private Font(int face, int style, int size) {
        this.face = face;
        this.style = style;
        this.size = size;
    }

    public static Font getFont(int face, int style, int size) {
        if (style < 0 || style > 7 || size != 0 && size != 8 && size != 16
                || face != 0 && face != 32 && face != 64) throw new IllegalArgumentException();
        return new Font(face, style, size);
    }

    public static Font getFont(int use) {
        return DEFAULT;
    }

    public static Font getDefaultFont() {
        return DEFAULT;
    }

    public int getFace() {
        return face;
    }

    public int getStyle() {
        return style;
    }

    public int getSize() {
        return size;
    }

    public boolean isPlain() {
        return style == 0;
    }

    public boolean isBold() {
        return (style & 1) != 0;
    }

    public boolean isItalic() {
        return (style & 2) != 0;
    }

    public boolean isUnderlined() {
        return (style & 4) != 0;
    }

    /* Letters are 11, 13 or 16 pixels; see the page's font(). */
    public int getHeight() {
        return size == SIZE_SMALL ? 13 : size == SIZE_LARGE ? 19 : 16;
    }

    public int getBaselinePosition() {
        return size == SIZE_SMALL ? 10 : size == SIZE_LARGE ? 15 : 12;
    }

    private native int width(String s);

    public int stringWidth(String s) {
        if (s == null) throw new NullPointerException();
        return width(s);
    }

    public int substringWidth(String s, int off, int n) {
        return width(s.substring(off, off + n));
    }

    public int charWidth(char c) {
        return width(String.valueOf(c));
    }

    public int charsWidth(char[] c, int off, int n) {
        return width(new String(c, off, n));
    }
}
