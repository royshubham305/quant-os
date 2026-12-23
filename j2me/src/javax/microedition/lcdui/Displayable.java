package javax.microedition.lcdui;

import java.util.Vector;
import quant.Ui;

public abstract class Displayable {
    String title;
    Ticker ticker;
    final Vector commands = new Vector();
    CommandListener listener;

    Displayable() {
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
        changed();
    }

    public Ticker getTicker() {
        return ticker;
    }

    public void setTicker(Ticker t) {
        ticker = t;
        changed();
    }

    public boolean isShown() {
        return Display.ONE.getCurrent() == this;
    }

    public int getWidth() {
        return Ui.width();
    }

    public int getHeight() {
        return Ui.height();
    }

    public void addCommand(Command c) {
        if (c == null) throw new NullPointerException();
        if (commands.contains(c)) return;
        commands.addElement(c);
        sendCommands();
    }

    public void removeCommand(Command c) {
        if (commands.removeElement(c)) sendCommands();
    }

    public void setCommandListener(CommandListener l) {
        listener = l;
    }

    protected void sizeChanged(int w, int h) {
    }

    void sendCommands() {
        if (!isShown()) return;
        int n = commands.size();
        String[] labels = new String[n];
        int[] types = new int[n];
        int[] priorities = new int[n];
        for (int i = 0; i < n; i++) {
            Command c = (Command) commands.elementAt(i);
            labels[i] = c.getLabel();
            types[i] = c.getCommandType();
            priorities[i] = c.getPriority();
        }
        Ui.commands(labels, types, priorities);
    }

    void changed() {
    }

    void show(boolean fresh) {
        sendCommands();
    }

    void event(int type, int a, int b) {
        if (type == Display.COMMAND && listener != null && a < commands.size()) {
            listener.commandAction((Command) commands.elementAt(a), this);
        }
    }
}
