package javax.microedition.lcdui;

import java.io.IOException;
import java.io.InputStream;

public class Image {
    private int width;
    private int height;
    private boolean mutable;

    private Image() {
    }

    private native void blank(int w, int h, boolean white);

    /** Waits until the browser has decoded the picture. False: it could not. */
    private native boolean decode(byte[] data, int off, int n);

    private native void pixels(int[] rgb, int w, int h, boolean alpha);

    private native void part(Image from, int x, int y, int w, int h, int transform);

    public static Image createImage(int w, int h) {
        if (w <= 0 || h <= 0) throw new IllegalArgumentException();
        Image i = new Image();
        i.blank(w, h, true);
        i.mutable = true;
        return i;
    }

    public static Image $clear(int w, int h) {
        Image i = new Image();
        i.blank(w, h, false);
        i.mutable = true;
        return i;
    }

    public static Image createImage(Image from) {
        return from.mutable ? createImage(from, 0, 0, from.width, from.height, 0) : from;
    }

    public static Image createImage(byte[] data, int off, int n) {
        if (off < 0 || n < 0 || off + n > data.length) throw new ArrayIndexOutOfBoundsException();
        Image i = new Image();
        if (!i.decode(data, off, n)) throw new IllegalArgumentException("not a picture");
        return i;
    }

    public static Image createImage(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream(4096);
        byte[] b = new byte[4096];
        for (int n; (n = in.read(b)) > 0; ) all.write(b, 0, n);
        Image i = new Image();
        if (!i.decode(all.toByteArray(), 0, all.size())) throw new IOException("not a picture");
        return i;
    }

    public static Image createImage(String name) throws IOException {
        if (name == null) throw new NullPointerException();
        InputStream in = Image.class.getResourceAsStream(name);
        if (in == null) throw new IOException("no such picture: " + name);
        return createImage(in);
    }

    public static Image createImage(Image from, int x, int y, int w, int h, int transform) {
        if (x < 0 || y < 0 || w <= 0 || h <= 0 || x + w > from.width || y + h > from.height) {
            throw new IllegalArgumentException();
        }
        Image i = new Image();
        i.part(from, x, y, w, h, transform);
        return i;
    }

    public static Image createRGBImage(int[] rgb, int w, int h, boolean alpha) {
        if (w <= 0 || h <= 0) throw new IllegalArgumentException();
        if (rgb.length < w * h) throw new ArrayIndexOutOfBoundsException();
        Image i = new Image();
        i.pixels(rgb, w, h, alpha);
        return i;
    }

    public Graphics getGraphics() {
        if (!mutable) throw new IllegalStateException();
        return new Graphics(this);
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public boolean isMutable() {
        return mutable;
    }

    public native void getRGB(int[] rgb, int off, int scan, int x, int y, int w, int h);
}
