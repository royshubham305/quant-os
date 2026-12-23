package javax.microedition.lcdui;

public abstract class CustomItem extends Item {
    protected static final int TRAVERSE_HORIZONTAL = 1;
    protected static final int TRAVERSE_VERTICAL = 2;
    protected static final int KEY_PRESS = 4;
    protected static final int KEY_RELEASE = 8;
    protected static final int KEY_REPEAT = 16;
    protected static final int POINTER_PRESS = 32;
    protected static final int POINTER_RELEASE = 64;
    protected static final int POINTER_DRAG = 128;
    protected static final int NONE = 0;

    protected CustomItem(String label) {
        super(label);
    }

    protected abstract int getMinContentWidth();

    protected abstract int getMinContentHeight();

    protected abstract int getPrefContentWidth(int h);

    protected abstract int getPrefContentHeight(int w);

    protected abstract void paint(Graphics g, int w, int h);

    /* Drawn as a picture; it cannot be operated. */
    void build(int id) {
        int w = Math.max(1, Math.min(getPrefContentWidth(-1), quant.Ui.width()));
        int h = Math.max(1, getPrefContentHeight(w));
        Image i = Image.createImage(w, h);
        paint(i.getGraphics(), w, h);
        quant.Ui.image(id, label, i, null, hasAction());
    }

    protected final int getInteractionModes() {
        return NONE;
    }

    public int getGameAction(int code) {
        return 0;
    }

    protected final void invalidate() {
        changed();
    }

    protected final void repaint() {
        changed();
    }

    protected final void repaint(int x, int y, int w, int h) {
        changed();
    }

    protected void sizeChanged(int w, int h) {
    }

    protected boolean traverse(int dir, int w, int h, int[] visible) {
        return false;
    }

    protected void traverseOut() {
    }

    protected void keyPressed(int code) {
    }

    protected void keyReleased(int code) {
    }

    protected void keyRepeated(int code) {
    }

    protected void pointerPressed(int x, int y) {
    }

    protected void pointerReleased(int x, int y) {
    }

    protected void pointerDragged(int x, int y) {
    }

    protected void showNotify() {
    }

    protected void hideNotify() {
    }
}
