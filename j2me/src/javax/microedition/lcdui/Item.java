package javax.microedition.lcdui;

import java.util.Vector;

public abstract class Item {
    public static final int PLAIN = 0;
    public static final int HYPERLINK = 1;
    public static final int BUTTON = 2;
    public static final int LAYOUT_DEFAULT = 0;
    public static final int LAYOUT_LEFT = 1;
    public static final int LAYOUT_RIGHT = 2;
    public static final int LAYOUT_CENTER = 3;
    public static final int LAYOUT_TOP = 0x10;
    public static final int LAYOUT_BOTTOM = 0x20;
    public static final int LAYOUT_VCENTER = 0x30;
    public static final int LAYOUT_NEWLINE_BEFORE = 0x100;
    public static final int LAYOUT_NEWLINE_AFTER = 0x200;
    public static final int LAYOUT_SHRINK = 0x400;
    public static final int LAYOUT_EXPAND = 0x800;
    public static final int LAYOUT_VSHRINK = 0x1000;
    public static final int LAYOUT_VEXPAND = 0x2000;
    public static final int LAYOUT_2 = 0x4000;
    String label;
    Form form;
    /** Set instead of form when the item is the inside of a TextBox. */
    Screen owner;
    private int layout;
    private int preferredWidth = -1;
    private int preferredHeight = -1;
    private final Vector commands = new Vector();
    private Command main;
    private ItemCommandListener listener;

    Item(String label) {
        this.label = label;
    }

    abstract void build(int id);

    /** Returns true when the user changed the item's value. */
    boolean event(int value, String text) {
        return false;
    }

    void changed() {
        if (form != null) form.changed();
        else if (owner != null) owner.changed();
    }

    boolean hasAction() {
        return listener != null && (main != null || !commands.isEmpty());
    }

    void act() {
        if (hasAction()) listener.commandAction(main != null ? main : (Command) commands.elementAt(0), this);
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String s) {
        label = s;
        changed();
    }

    public int getLayout() {
        return layout;
    }

    public void setLayout(int l) {
        layout = l;
    }

    public void addCommand(Command c) {
        if (c == null) throw new NullPointerException();
        if (!commands.contains(c)) commands.addElement(c);
        changed();
    }

    public void removeCommand(Command c) {
        commands.removeElement(c);
        if (main == c) main = null;
        changed();
    }

    public void setDefaultCommand(Command c) {
        main = c;
        if (c != null) addCommand(c);
    }

    public void setItemCommandListener(ItemCommandListener l) {
        listener = l;
        changed();
    }

    public int getPreferredWidth() {
        return preferredWidth < 0 ? getMinimumWidth() : preferredWidth;
    }

    public int getPreferredHeight() {
        return preferredHeight < 0 ? getMinimumHeight() : preferredHeight;
    }

    public void setPreferredSize(int w, int h) {
        preferredWidth = w;
        preferredHeight = h;
    }

    public int getMinimumWidth() {
        return 16;
    }

    public int getMinimumHeight() {
        return 16;
    }

    public void notifyStateChanged() {
        if (form == null) throw new IllegalStateException();
        form.notifyListener(this);
    }
}
