package javax.microedition.lcdui;

import java.util.Vector;

/** The entries behind both List and ChoiceGroup. */
final class Options {
    private static final class Entry {
        String text;
        Image image;
        Font font;
        boolean on;
    }

    final int type;
    private final Vector all = new Vector();

    Options(int type, String[] texts, Image[] images) {
        this.type = type;
        if (images != null && images.length != texts.length) throw new IllegalArgumentException();
        for (int i = 0; i < texts.length; i++) insert(i, texts[i], images == null ? null : images[i]);
    }

    private Entry at(int i) {
        if (i < 0 || i >= all.size()) throw new IndexOutOfBoundsException();
        return (Entry) all.elementAt(i);
    }

    int size() {
        return all.size();
    }

    String text(int i) {
        return at(i).text;
    }

    Image image(int i) {
        return at(i).image;
    }

    Font font(int i) {
        Font f = at(i).font;
        return f == null ? Font.getDefaultFont() : f;
    }

    void font(int i, Font f) {
        at(i).font = f;
    }

    int insert(int i, String s, Image image) {
        if (s == null) throw new NullPointerException();
        if (i < 0 || i > all.size()) throw new IndexOutOfBoundsException();
        Entry e = new Entry();
        e.text = s;
        e.image = image;
        e.on = type != Choice.MULTIPLE && all.isEmpty();
        all.insertElementAt(e, i);
        return i;
    }

    void delete(int i) {
        boolean was = at(i).on;
        all.removeElementAt(i);
        if (was && type != Choice.MULTIPLE && !all.isEmpty()) at(Math.min(i, all.size() - 1)).on = true;
    }

    void clear() {
        all.removeAllElements();
    }

    void set(int i, String s, Image image) {
        if (s == null) throw new NullPointerException();
        Entry e = at(i);
        e.text = s;
        e.image = image;
    }

    boolean on(int i) {
        return at(i).on;
    }

    void select(int i, boolean on) {
        Entry e = at(i);
        if (type == Choice.MULTIPLE) {
            e.on = on;
        } else if (on) {
            for (int k = 0; k < all.size(); k++) at(k).on = false;
            e.on = true;
        }
    }

    int selected() {
        if (type == Choice.MULTIPLE) return -1;
        for (int i = 0; i < all.size(); i++) if (at(i).on) return i;
        return -1;
    }

    int flags(boolean[] on) {
        if (on.length < all.size()) throw new IllegalArgumentException();
        int n = 0;
        for (int i = 0; i < on.length; i++) {
            on[i] = i < all.size() && at(i).on;
            if (on[i]) n++;
        }
        return n;
    }

    void flags(boolean[] on, boolean set) {
        if (on.length < all.size()) throw new IllegalArgumentException();
        if (type == Choice.MULTIPLE) {
            for (int i = 0; i < all.size(); i++) at(i).on = on[i];
            return;
        }
        for (int i = 0; i < all.size(); i++) {
            if (on[i]) {
                select(i, true);
                return;
            }
        }
        if (!all.isEmpty()) select(0, true);
    }

    void build(int id, String label) {
        int n = all.size();
        String[] texts = new String[n];
        Image[] images = new Image[n];
        boolean[] on = new boolean[n];
        for (int i = 0; i < n; i++) {
            Entry e = at(i);
            texts[i] = e.text;
            images[i] = e.image;
            on[i] = e.on;
        }
        quant.Ui.choice(id, label, type, texts, images, on);
    }
}
