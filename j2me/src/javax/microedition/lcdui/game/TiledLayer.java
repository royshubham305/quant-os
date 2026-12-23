package javax.microedition.lcdui.game;

import java.util.Vector;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

public class TiledLayer extends Layer {
    private final int columns;
    private final int rows;
    private final int[] cells;
    private final Vector animated = new Vector();
    Image image;
    int tw;
    int th;
    private int across;
    private int tiles;

    public TiledLayer(int columns, int rows, Image image, int tw, int th) {
        if (columns < 1 || rows < 1) throw new IllegalArgumentException();
        this.columns = columns;
        this.rows = rows;
        cells = new int[columns * rows];
        setStaticTileSet(image, tw, th);
    }

    public void setStaticTileSet(Image i, int w, int h) {
        if (w < 1 || h < 1 || i.getWidth() % w != 0 || i.getHeight() % h != 0) throw new IllegalArgumentException();
        int n = i.getWidth() / w * (i.getHeight() / h);
        if (n < tiles) {
            for (int k = 0; k < cells.length; k++) cells[k] = 0;
            animated.removeAllElements();
        }
        image = i;
        tw = w;
        th = h;
        across = i.getWidth() / w;
        tiles = n;
        width = columns * w;
        height = rows * h;
    }

    private void check(int tile) {
        if (tile > tiles || -tile > animated.size()) throw new IndexOutOfBoundsException();
    }

    public int createAnimatedTile(int tile) {
        if (tile < 0) throw new IndexOutOfBoundsException();
        check(tile);
        animated.addElement(new Integer(tile));
        return -animated.size();
    }

    public void setAnimatedTile(int which, int tile) {
        if (which >= 0 || tile < 0) throw new IndexOutOfBoundsException();
        check(tile);
        animated.setElementAt(new Integer(tile), -which - 1);
    }

    public int getAnimatedTile(int which) {
        if (which >= 0) throw new IndexOutOfBoundsException();
        return ((Integer) animated.elementAt(-which - 1)).intValue();
    }

    private int at(int c, int r) {
        if (c < 0 || r < 0 || c >= columns || r >= rows) throw new IndexOutOfBoundsException();
        return r * columns + c;
    }

    public void setCell(int c, int r, int tile) {
        int i = at(c, r);
        check(tile);
        cells[i] = tile;
    }

    public int getCell(int c, int r) {
        return cells[at(c, r)];
    }

    public void fillCells(int c, int r, int nc, int nr, int tile) {
        if (nc < 0 || nr < 0) throw new IllegalArgumentException();
        check(tile);
        for (int y = r; y < r + nr; y++) for (int x = c; x < c + nc; x++) cells[at(x, y)] = tile;
    }

    /** The picture tile shown in a cell, 0 for none (also outside the map). */
    int tile(int c, int r) {
        if (c < 0 || r < 0 || c >= columns || r >= rows) return 0;
        int t = cells[r * columns + c];
        return t < 0 ? getAnimatedTile(t) : t;
    }

    int tileX(int t) {
        return (t - 1) % across * tw;
    }

    int tileY(int t) {
        return (t - 1) / across * th;
    }

    public final int getCellWidth() {
        return tw;
    }

    public final int getCellHeight() {
        return th;
    }

    public final int getColumns() {
        return columns;
    }

    public final int getRows() {
        return rows;
    }

    public final void paint(Graphics g) {
        if (!isVisible()) return;
        /* Only the cells inside the clip: maps are far larger than the screen. */
        int cx = g.getClipX() - x, cy = g.getClipY() - y;
        int c1 = Math.max(0, cx / tw - 1), r1 = Math.max(0, cy / th - 1);
        int c2 = Math.min(columns, (cx + g.getClipWidth()) / tw + 1);
        int r2 = Math.min(rows, (cy + g.getClipHeight()) / th + 1);
        for (int r = r1; r < r2; r++) {
            for (int c = c1; c < c2; c++) {
                int t = tile(c, r);
                if (t > 0) g.drawRegion(image, tileX(t), tileY(t), tw, th, 0, x + c * tw, y + r * th, 0);
            }
        }
    }
}
