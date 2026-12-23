package com.nokia.mid.ui;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

public class DirectUtils {
    private DirectUtils() {
    }

    public static DirectGraphics getDirectGraphics(Graphics g) {
        return new Direct(g);
    }

    public static Image createImage(byte[] data, int off, int n) {
        return Image.createImage(data, off, n);
    }

    public static Image createImage(int w, int h, int argb) {
        Image i = Image.$clear(w, h);
        Graphics g = i.getGraphics();
        g.$argb(argb);
        g.fillRect(0, 0, w, h);
        return i;
    }
}
