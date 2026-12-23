package javax.microedition.lcdui;

import quant.Ui;

public class Alert extends Screen {
    public static final int FOREVER = -2;
    public static final Command DISMISS_COMMAND = new Command("OK", Command.OK, 0);
    Displayable next;
    private String text;
    private Image image;
    private AlertType type;
    private int timeout = 3000;
    private int showing;

    public Alert(String title) {
        this(title, null, null, null);
    }

    public Alert(String title, String text, Image image, AlertType type) {
        this.title = title;
        this.text = text;
        this.image = image;
        this.type = type;
        commands.addElement(DISMISS_COMMAND);
    }

    int kind() {
        return 3;
    }

    void build() {
        if (image != null) Ui.image(-1, null, image, null, false);
        if (text != null) Ui.text(-1, null, text, 0, false);
    }

    void show(boolean fresh) {
        super.show(fresh);
        if (!fresh) return;
        if (type != null) type.playSound(Display.ONE);
        final int mine = ++showing;
        if (timeout == FOREVER || commands.size() > 1) return;
        new Thread() {
            public void run() {
                try {
                    sleep(timeout);
                } catch (InterruptedException e) {
                    /* closes now */
                }
                if (mine == showing && isShown()) quant.Main.post(Display.ALERT_DONE);
            }
        }.start();
    }

    void event(int t, int a, int b) {
        if (t == Display.ALERT_DONE) {
            done(DISMISS_COMMAND);
        } else if (t == Display.COMMAND && a < commands.size()) {
            done((Command) commands.elementAt(a));
        } else {
            super.event(t, a, b);
        }
    }

    private void done(Command c) {
        showing++;
        if (listener != null) listener.commandAction(c, this);
        else if (next != null) Display.ONE.setCurrent(next);
    }

    public void addCommand(Command c) {
        if (c == DISMISS_COMMAND) return;
        commands.removeElement(DISMISS_COMMAND);
        super.addCommand(c);
    }

    public void removeCommand(Command c) {
        if (c == DISMISS_COMMAND) return;
        super.removeCommand(c);
        if (commands.isEmpty()) super.addCommand(DISMISS_COMMAND);
    }

    public int getDefaultTimeout() {
        return 3000;
    }

    public int getTimeout() {
        return timeout;
    }

    public void setTimeout(int ms) {
        if (ms <= 0 && ms != FOREVER) throw new IllegalArgumentException();
        timeout = ms;
    }

    public AlertType getType() {
        return type;
    }

    public void setType(AlertType t) {
        type = t;
    }

    public String getString() {
        return text;
    }

    public void setString(String s) {
        text = s;
        changed();
    }

    public Image getImage() {
        return image;
    }

    public void setImage(Image i) {
        image = i;
        changed();
    }

    public void setIndicator(Gauge g) {
    }

    public Gauge getIndicator() {
        return null;
    }
}
