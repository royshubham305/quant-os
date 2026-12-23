package javax.microedition.lcdui.game;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

public class Sprite extends Layer {
    public static final int TRANS_NONE = 0;
    public static final int TRANS_MIRROR_ROT180 = 1;
    public static final int TRANS_MIRROR = 2;
    public static final int TRANS_ROT180 = 3;
    public static final int TRANS_MIRROR_ROT270 = 4;
    public static final int TRANS_ROT90 = 5;
    public static final int TRANS_ROT270 = 6;
    public static final int TRANS_MIRROR_ROT90 = 7;

    private Image image;
    private int fw, fh, across, raw;
    private int[] sequence;
    private int frame;
    private int transform;
    private int refX, refY;
    private int bx, by, bw, bh;

    public Sprite(Image image) {
        this(image, image.getWidth(), image.getHeight());
    }

    public Sprite(Image image, int w, int h) {
        frames(image, w, h);
        plain();
        bw = w;
        bh = h;
        size();
    }

    public Sprite(Sprite s) {
        image = s.image;
        fw = s.fw;
        fh = s.fh;
        across = s.across;
        raw = s.raw;
        sequence = new int[s.sequence.length];
        System.arraycopy(s.sequence, 0, sequence, 0, sequence.length);
        frame = s.frame;
        transform = s.transform;
        refX = s.refX;
        refY = s.refY;
        bx = s.bx;
        by = s.by;
        bw = s.bw;
        bh = s.bh;
        x = s.x;
        y = s.y;
        width = s.width;
        height = s.height;
        setVisible(s.isVisible());
    }

    private void frames(Image i, int w, int h) {
        if (w < 1 || h < 1 || i.getWidth() % w != 0 || i.getHeight() % h != 0) throw new IllegalArgumentException();
        image = i;
        fw = w;
        fh = h;
        across = i.getWidth() / w;
        raw = across * (i.getHeight() / h);
    }

    private void plain() {
        sequence = new int[raw];
        for (int i = 0; i < raw; i++) sequence[i] = i;
    }

    private void size() {
        boolean side = transform >= 4;
        width = side ? fh : fw;
        height = side ? fw : fh;
    }

    public void setImage(Image i, int w, int h) {
        int refAtX = getRefPixelX(), refAtY = getRefPixelY();
        boolean sameSize = w == fw && h == fh;
        int before = raw;
        frames(i, w, h);
        if (raw < before) {
            frame = 0;
            plain();
        }
        if (!sameSize) {
            bx = by = 0;
            bw = w;
            bh = h;
            size();
            setRefPixelPosition(refAtX, refAtY);
        }
    }

    /** Where a point of the untransformed frame lands in the transformed one. */
    private static int mapX(int t, int px, int py, int w, int h) {
        switch (t) {
            case TRANS_MIRROR:
            case TRANS_ROT180:
                return w - 1 - px;
            case TRANS_MIRROR_ROT270:
            case TRANS_ROT270:
                return py;
            case TRANS_ROT90:
            case TRANS_MIRROR_ROT90:
                return h - 1 - py;
            default:
                return px;
        }
    }

    private static int mapY(int t, int px, int py, int w, int h) {
        switch (t) {
            case TRANS_MIRROR_ROT180:
            case TRANS_ROT180:
                return h - 1 - py;
            case TRANS_MIRROR_ROT270:
            case TRANS_ROT90:
                return px;
            case TRANS_ROT270:
            case TRANS_MIRROR_ROT90:
                return w - 1 - px;
            default:
                return py;
        }
    }

    public void defineReferencePixel(int px, int py) {
        refX = px;
        refY = py;
    }

    public int getRefPixelX() {
        return x + mapX(transform, refX, refY, fw, fh);
    }

    public int getRefPixelY() {
        return y + mapY(transform, refX, refY, fw, fh);
    }

    public void setRefPixelPosition(int px, int py) {
        x = px - mapX(transform, refX, refY, fw, fh);
        y = py - mapY(transform, refX, refY, fw, fh);
    }

    public void setTransform(int t) {
        if (t < 0 || t > 7) throw new IllegalArgumentException();
        int px = getRefPixelX(), py = getRefPixelY();
        transform = t;
        size();
        setRefPixelPosition(px, py);
    }

    public void setFrame(int i) {
        if (i < 0 || i >= sequence.length) throw new IndexOutOfBoundsException();
        frame = i;
    }

    public final int getFrame() {
        return frame;
    }

    public int getRawFrameCount() {
        return raw;
    }

    public int getFrameSequenceLength() {
        return sequence.length;
    }

    public void nextFrame() {
        frame = (frame + 1) % sequence.length;
    }

    public void prevFrame() {
        frame = (frame + sequence.length - 1) % sequence.length;
    }

    public void setFrameSequence(int[] s) {
        if (s == null) {
            plain();
        } else {
            if (s.length < 1) throw new IllegalArgumentException();
            for (int i = 0; i < s.length; i++) {
                if (s[i] < 0 || s[i] >= raw) throw new ArrayIndexOutOfBoundsException();
            }
            sequence = new int[s.length];
            System.arraycopy(s, 0, sequence, 0, s.length);
        }
        frame = 0;
    }

    private int frameX() {
        return sequence[frame] % across * fw;
    }

    private int frameY() {
        return sequence[frame] / across * fh;
    }

    public final void paint(Graphics g) {
        if (isVisible()) g.drawRegion(image, frameX(), frameY(), fw, fh, transform, x, y, 0);
    }

    public void defineCollisionRectangle(int x, int y, int w, int h) {
        if (w < 0 || h < 0) throw new IllegalArgumentException();
        bx = x;
        by = y;
        bw = w;
        bh = h;
    }

    /** The collision rectangle on the screen: left, top, right, bottom. */
    private int[] box() {
        int x1 = mapX(transform, bx, by, fw, fh), y1 = mapY(transform, bx, by, fw, fh);
        int x2 = mapX(transform, bx + bw - 1, by + bh - 1, fw, fh);
        int y2 = mapY(transform, bx + bw - 1, by + bh - 1, fw, fh);
        return new int[] {x + Math.min(x1, x2), y + Math.min(y1, y2),
                x + Math.max(x1, x2) + 1, y + Math.max(y1, y2) + 1};
    }

    private static int[] overlap(int[] a, int[] b) {
        int[] o = {Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.min(a[2], b[2]), Math.min(a[3], b[3])};
        return o[0] < o[2] && o[1] < o[3] ? o : null;
    }

    /** Which pixels of a transformed piece are solid, row by row. */
    private static boolean[] solid(Image i, int sx, int sy, int w, int h, int t, int x, int y, int[] o) {
        int[] rgb = new int[w * h];
        i.getRGB(rgb, 0, w, sx, sy, w, h);
        int ow = o[2] - o[0];
        boolean[] out = new boolean[ow * (o[3] - o[1])];
        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                int X = x + mapX(t, px, py, w, h), Y = y + mapY(t, px, py, w, h);
                if (X < o[0] || Y < o[1] || X >= o[2] || Y >= o[3]) continue;
                out[(Y - o[1]) * ow + X - o[0]] = rgb[py * w + px] >>> 24 != 0;
            }
        }
        return out;
    }

    private boolean hits(int[] o, Image i, int sx, int sy, int w, int h, int t, int x, int y) {
        boolean[] a = solid(image, frameX(), frameY(), fw, fh, transform, this.x, this.y, o);
        boolean[] b = solid(i, sx, sy, w, h, t, x, y, o);
        for (int k = 0; k < a.length; k++) if (a[k] && b[k]) return true;
        return false;
    }

    public final boolean collidesWith(Sprite s, boolean pixels) {
        if (!isVisible() || !s.isVisible()) return false;
        int[] o = overlap(box(), s.box());
        return o != null && (!pixels
                || hits(o, s.image, s.frameX(), s.frameY(), s.fw, s.fh, s.transform, s.x, s.y));
    }

    public final boolean collidesWith(Image i, int ix, int iy, boolean pixels) {
        if (!isVisible()) return false;
        int[] o = overlap(box(), new int[] {ix, iy, ix + i.getWidth(), iy + i.getHeight()});
        return o != null && (!pixels || hits(o, i, 0, 0, i.getWidth(), i.getHeight(), 0, ix, iy));
    }

    public final boolean collidesWith(TiledLayer l, boolean pixels) {
        if (!isVisible() || !l.isVisible()) return false;
        int[] o = overlap(box(), new int[] {l.x, l.y, l.x + l.width, l.y + l.height});
        if (o == null) return false;
        for (int r = (o[1] - l.y) / l.th; r <= (o[3] - 1 - l.y) / l.th; r++) {
            for (int c = (o[0] - l.x) / l.tw; c <= (o[2] - 1 - l.x) / l.tw; c++) {
                int t = l.tile(c, r);
                if (t == 0) continue;
                if (!pixels) return true;
                int cx = l.x + c * l.tw, cy = l.y + r * l.th;
                int[] cell = overlap(o, new int[] {cx, cy, cx + l.tw, cy + l.th});
                if (cell != null && hits(cell, l.image, l.tileX(t), l.tileY(t), l.tw, l.th, 0, cx, cy)) return true;
            }
        }
        return false;
    }
}
