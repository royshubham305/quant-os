package com.nokia.mid.ui;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

final class Direct implements DirectGraphics {
    private final Graphics g;
    private int alpha = 255;

    Direct(Graphics g) {
        this.g = g;
    }

    /* Nokia turns counter-clockwise and flips after that; MIDP mirrors first
       and then turns clockwise. */
    private static int transform(int m) {
        boolean h = (m & FLIP_HORIZONTAL) != 0, v = (m & FLIP_VERTICAL) != 0;
        int turn = (360 - (m & 0xfff)) % 360;
        if (h && v) return turn(turn + 180);
        if (h) return mirror((360 - turn) % 360);
        if (v) return mirror((540 - turn) % 360);
        return turn(turn);
    }

    private static int turn(int d) {
        d %= 360;
        return d == 90 ? 5 : d == 180 ? 3 : d == 270 ? 6 : 0;
    }

    private static int mirror(int d) {
        return d == 90 ? 7 : d == 180 ? 1 : d == 270 ? 4 : 2;
    }

    public void setARGBColor(int argb) {
        alpha = argb >>> 24;
        g.$argb(argb);
    }

    public int getAlphaComponent() {
        return alpha;
    }

    public void drawImage(Image i, int x, int y, int anchor, int m) {
        g.drawRegion(i, 0, 0, i.getWidth(), i.getHeight(), transform(m), x, y, anchor);
    }

    public void drawTriangle(int x1, int y1, int x2, int y2, int x3, int y3, int argb) {
        drawPolygon(new int[] {x1, x2, x3}, 0, new int[] {y1, y2, y3}, 0, 3, argb);
    }

    public void fillTriangle(int x1, int y1, int x2, int y2, int x3, int y3, int argb) {
        fillPolygon(new int[] {x1, x2, x3}, 0, new int[] {y1, y2, y3}, 0, 3, argb);
    }

    public void drawPolygon(int[] xs, int xAt, int[] ys, int yAt, int n, int argb) {
        setARGBColor(argb);
        g.$polygon(xs, xAt, ys, yAt, n, false);
    }

    public void fillPolygon(int[] xs, int xAt, int[] ys, int yAt, int n, int argb) {
        setARGBColor(argb);
        g.$polygon(xs, xAt, ys, yAt, n, true);
    }

    private void draw(int[] argb, int x, int y, int w, int h, int m) {
        Image i = Image.createRGBImage(argb, w, h, true);
        g.drawRegion(i, 0, 0, w, h, transform(m), x, y, 0);
    }

    public void drawPixels(int[] p, boolean alpha, int off, int scan, int x, int y, int w, int h, int m, int format) {
        if (w <= 0 || h <= 0) return;
        int[] out = new int[w * h];
        for (int r = 0; r < h; r++) {
            for (int c = 0; c < w; c++) {
                int v = p[off + r * scan + c];
                out[r * w + c] = alpha && format == TYPE_INT_8888_ARGB ? v : v | 0xff000000;
            }
        }
        draw(out, x, y, w, h, m);
    }

    private static int wide(int v, int format, boolean alpha) {
        int a = 255, r, g, b;
        if (format == TYPE_USHORT_565_RGB) {
            r = (v >> 11 & 31) * 255 / 31;
            g = (v >> 5 & 63) * 255 / 63;
            b = (v & 31) * 255 / 31;
        } else if (format == TYPE_USHORT_555_RGB || format == TYPE_USHORT_1555_ARGB) {
            if (format == TYPE_USHORT_1555_ARGB && alpha) a = (v & 0x8000) != 0 ? 255 : 0;
            r = (v >> 10 & 31) * 255 / 31;
            g = (v >> 5 & 31) * 255 / 31;
            b = (v & 31) * 255 / 31;
        } else {
            if (format == TYPE_USHORT_4444_ARGB && alpha) a = (v >> 12 & 15) * 17;
            r = (v >> 8 & 15) * 17;
            g = (v >> 4 & 15) * 17;
            b = (v & 15) * 17;
        }
        return a << 24 | r << 16 | g << 8 | b;
    }

    private static int narrow(int v, int format) {
        int a = v >>> 24, r = v >> 16 & 255, g = v >> 8 & 255, b = v & 255;
        if (format == TYPE_USHORT_565_RGB) return r >> 3 << 11 | g >> 2 << 5 | b >> 3;
        if (format == TYPE_USHORT_555_RGB) return r >> 3 << 10 | g >> 3 << 5 | b >> 3;
        if (format == TYPE_USHORT_1555_ARGB) return a >> 7 << 15 | r >> 3 << 10 | g >> 3 << 5 | b >> 3;
        return (format == TYPE_USHORT_4444_ARGB ? a >> 4 << 12 : 0) | r >> 4 << 8 | g >> 4 << 4 | b >> 4;
    }

    public void drawPixels(short[] p, boolean alpha, int off, int scan, int x, int y, int w, int h, int m, int format) {
        if (w <= 0 || h <= 0) return;
        int[] out = new int[w * h];
        for (int r = 0; r < h; r++) {
            for (int c = 0; c < w; c++) out[r * w + c] = wide(p[off + r * scan + c], format, alpha);
        }
        draw(out, x, y, w, h, m);
    }

    public void drawPixels(byte[] p, byte[] mask, int off, int scan, int x, int y, int w, int h, int m, int format) {
        if (w <= 0 || h <= 0) return;
        int[] out = new int[w * h];
        for (int r = 0; r < h; r++) {
            for (int c = 0; c < w; c++) {
                int v, a = 255;
                if (format == TYPE_BYTE_8_RGB) {
                    int b = p[off + r * scan + c];
                    v = (b >> 5 & 7) * 255 / 7 << 16 | (b >> 2 & 7) * 255 / 7 << 8 | (b & 3) * 85;
                    if (mask != null) a = mask[off + r * scan + c] & 255;
                } else {
                    boolean tall = format == TYPE_BYTE_1_GRAY_VERTICAL;
                    int bit = off + (tall ? 0 : r * scan) + c;
                    int at = tall ? (r >> 3) * scan + bit : bit >> 3;
                    int shift = tall ? r & 7 : 7 - (bit & 7);
                    v = (p[at] >> shift & 1) != 0 ? 0 : 0xffffff;
                    if (mask != null) a = (mask[at] >> shift & 1) != 0 ? 0 : 255;
                }
                out[r * w + c] = a << 24 | v;
            }
        }
        draw(out, x, y, w, h, m);
    }

    public void getPixels(int[] p, int off, int scan, int x, int y, int w, int h, int format) {
        g.$target().getRGB(p, off, scan, x + g.getTranslateX(), y + g.getTranslateY(), w, h);
    }

    public void getPixels(short[] p, int off, int scan, int x, int y, int w, int h, int format) {
        int[] all = new int[w * h];
        getPixels(all, 0, w, x, y, w, h, TYPE_INT_8888_ARGB);
        for (int r = 0; r < h; r++) {
            for (int c = 0; c < w; c++) p[off + r * scan + c] = (short) narrow(all[r * w + c], format);
        }
    }

    public void getPixels(byte[] p, byte[] mask, int off, int scan, int x, int y, int w, int h, int format) {
        throw new IllegalArgumentException();
    }

    public int getNativePixelFormat() {
        return TYPE_USHORT_4444_ARGB;
    }
}
