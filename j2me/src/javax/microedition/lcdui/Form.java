package javax.microedition.lcdui;

import java.util.Vector;

public class Form extends Screen {
    private final Vector items = new Vector();
    private ItemStateListener watcher;

    public Form(String title) {
        this.title = title;
    }

    public Form(String title, Item[] all) {
        this(title);
        if (all != null) for (int i = 0; i < all.length; i++) append(all[i]);
    }

    int kind() {
        return 1;
    }

    void build() {
        for (int i = 0; i < items.size(); i++) ((Item) items.elementAt(i)).build(i);
    }

    void notifyListener(Item i) {
        if (watcher != null) watcher.itemStateChanged(i);
    }

    void event(int type, int a, int b) {
        if (type != Display.ITEM) {
            super.event(type, a, b);
            return;
        }
        if (a < 0 || a >= items.size()) return;
        Item i = (Item) items.elementAt(a);
        if (b == -1) i.act();
        else if (i.event(b, quant.Main.text())) notifyListener(i);
    }

    private Item own(Item i) {
        if (i.form != null) throw new IllegalStateException();
        i.form = this;
        return i;
    }

    public int append(Item i) {
        items.addElement(own(i));
        changed();
        return items.size() - 1;
    }

    public int append(String s) {
        if (s == null) throw new NullPointerException();
        return append(new StringItem(null, s));
    }

    public int append(Image i) {
        return append(new ImageItem(null, i, 0, null));
    }

    public void insert(int at, Item i) {
        items.insertElementAt(i, at);
        own(i);
        changed();
    }

    public void delete(int at) {
        get(at).form = null;
        items.removeElementAt(at);
        changed();
    }

    public void deleteAll() {
        for (int i = 0; i < items.size(); i++) get(i).form = null;
        items.removeAllElements();
        changed();
    }

    public void set(int at, Item i) {
        get(at).form = null;
        items.setElementAt(own(i), at);
        changed();
    }

    public Item get(int i) {
        return (Item) items.elementAt(i);
    }

    public int size() {
        return items.size();
    }

    public void setItemStateListener(ItemStateListener l) {
        watcher = l;
    }
}
