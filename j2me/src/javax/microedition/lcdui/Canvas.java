package javax.microedition.lcdui;

import quant.Main;
import quant.Ui;

public abstract class Canvas extends Displayable {
    public static final int UP = 1;
    public static final int DOWN = 6;
    public static final int LEFT = 2;
    public static final int RIGHT = 5;
    public static final int FIRE = 8;
    public static final int GAME_A = 9;
    public static final int GAME_B = 10;
    public static final int GAME_C = 11;
    public static final int GAME_D = 12;
    public static final int KEY_NUM0 = 48;
    public static final int KEY_NUM1 = 49;
    public static final int KEY_NUM2 = 50;
    public static final int KEY_NUM3 = 51;
    public static final int KEY_NUM4 = 52;
    public static final int KEY_NUM5 = 53;
    public static final int KEY_NUM6 = 54;
    public static final int KEY_NUM7 = 55;
    public static final int KEY_NUM8 = 56;
    public static final int KEY_NUM9 = 57;
    public static final int KEY_STAR = 42;
    public static final int KEY_POUND = 35;

    private Image back;
    private boolean pending;
    private int x1, y1, x2, y2;

    protected Canvas() {
    }

    protected abstract void paint(Graphics g);

    protected void keyPressed(int code) {
    }

    protected void keyReleased(int code) {
    }

    protected void keyRepeated(int code) {
    }

    protected void pointerPressed(int x, int y) {
    }

    protected void pointerDragged(int x, int y) {
    }

    protected void pointerReleased(int x, int y) {
    }

    protected void showNotify() {
    }

    protected void hideNotify() {
    }

    public boolean isDoubleBuffered() {
        return true;
    }

    public boolean hasPointerEvents() {
        return true;
    }

    public boolean hasPointerMotionEvents() {
        return true;
    }

    public boolean hasRepeatEvents() {
        return true;
    }

    public void setFullScreenMode(boolean on) {
    }

    public int getGameAction(int code) {
        switch (code) {
            case -1:
            case KEY_NUM2:
                return UP;
            case -2:
            case KEY_NUM8:
                return DOWN;
            case -3:
            case KEY_NUM4:
                return LEFT;
            case -4:
            case KEY_NUM6:
                return RIGHT;
            case -5:
            case KEY_NUM5:
                return FIRE;
            case KEY_NUM7:
                return GAME_A;
            case KEY_NUM9:
                return GAME_B;
            case KEY_STAR:
                return GAME_C;
            case KEY_POUND:
                return GAME_D;
            default:
                return 0;
        }
    }

    public int getKeyCode(int action) {
        switch (action) {
            case UP:
                return -1;
            case DOWN:
                return -2;
            case LEFT:
                return -3;
            case RIGHT:
                return -4;
            case FIRE:
                return -5;
            case GAME_A:
                return KEY_NUM7;
            case GAME_B:
                return KEY_NUM9;
            case GAME_C:
                return KEY_STAR;
            case GAME_D:
                return KEY_POUND;
            default:
                throw new IllegalArgumentException();
        }
    }

    public String getKeyName(int code) {
        switch (code) {
            case -1:
                return "UP";
            case -2:
                return "DOWN";
            case -3:
                return "LEFT";
            case -4:
                return "RIGHT";
            case -5:
                return "SELECT";
            case -6:
                return "SOFT1";
            case -7:
                return "SOFT2";
            default:
                if (code <= 0) throw new IllegalArgumentException();
                return String.valueOf((char) code);
        }
    }

    public final void repaint() {
        repaint(0, 0, getWidth(), getHeight());
    }

    public final void repaint(int x, int y, int w, int h) {
        synchronized (commands) {
            if (!pending) {
                x1 = x;
                y1 = y;
                x2 = x + w;
                y2 = y + h;
                pending = true;
            } else {
                x1 = Math.min(x1, x);
                y1 = Math.min(y1, y);
                x2 = Math.max(x2, x + w);
                y2 = Math.max(y2, y + h);
            }
        }
        if (isShown()) Main.post(Display.PAINT);
    }

    /* Painted by the caller. Waiting for the event thread could lock up a game
       that holds a lock its paint() needs. */
    public final void serviceRepaints() {
        if (isShown()) draw();
    }

    private void draw() {
        int x, y, w, h;
        synchronized (commands) {
            if (!pending) return;
            pending = false;
            x = x1;
            y = y1;
            w = x2 - x1;
            h = y2 - y1;
        }
        if (back == null || back.getWidth() != getWidth() || back.getHeight() != getHeight()) {
            back = Image.createImage(getWidth(), getHeight());
            x = y = 0;
            w = getWidth();
            h = getHeight();
        }
        Graphics g = back.getGraphics();
        g.setClip(x, y, w, h);
        paint(g);
        if (isShown()) Ui.present(back);
    }

    void show(boolean fresh) {
        Ui.begin(0, title, null);
        Ui.end();
        super.show(fresh);
        if (fresh) showNotify();
        repaint();
    }

    void event(int type, int a, int b) {
        switch (type) {
            case Display.KEY_DOWN:
                keyPressed(a);
                break;
            case Display.KEY_UP:
                keyReleased(a);
                break;
            case Display.KEY_REPEAT:
                keyRepeated(a);
                break;
            case Display.POINTER_DOWN:
                pointerPressed(a, b);
                break;
            case Display.POINTER_MOVE:
                pointerDragged(a, b);
                break;
            case Display.POINTER_UP:
                pointerReleased(a, b);
                break;
            case Display.PAINT:
                draw();
                break;
            default:
                super.event(type, a, b);
        }
    }
}
