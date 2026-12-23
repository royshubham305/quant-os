package javax.microedition.lcdui;

public class List extends Screen implements Choice {
    public static final Command SELECT_COMMAND = new Command("Select", Command.SCREEN, 0);
    private final Options options;
    private Command select = SELECT_COMMAND;

    public List(String title, int type) {
        this(title, type, new String[0], null);
    }

    public List(String title, int type, String[] texts, Image[] images) {
        if (type < EXCLUSIVE || type > IMPLICIT) throw new IllegalArgumentException();
        this.title = title;
        options = new Options(type, texts, images);
    }

    int kind() {
        return 2;
    }

    void build() {
        options.build(0, null);
    }

    /* a: 0 the choice moved, 1 an entry was opened. b: entry, * 2 + on. */
    void event(int type, int a, int b) {
        if (type != Display.ITEM) {
            super.event(type, a, b);
            return;
        }
        int i = b >> 1;
        if (i < 0 || i >= size()) return;
        options.select(i, (b & 1) != 0);
        if (a == 1 && options.type == IMPLICIT && listener != null && select != null) {
            listener.commandAction(select, this);
        }
    }

    public void setSelectCommand(Command c) {
        select = c;
    }

    public int size() {
        return options.size();
    }

    public String getString(int i) {
        return options.text(i);
    }

    public Image getImage(int i) {
        return options.image(i);
    }

    public int append(String s, Image i) {
        int at = options.insert(options.size(), s, i);
        changed();
        return at;
    }

    public void insert(int at, String s, Image i) {
        options.insert(at, s, i);
        changed();
    }

    public void delete(int at) {
        options.delete(at);
        changed();
    }

    public void deleteAll() {
        options.clear();
        changed();
    }

    public void set(int at, String s, Image i) {
        options.set(at, s, i);
        changed();
    }

    public boolean isSelected(int i) {
        return options.on(i);
    }

    public int getSelectedIndex() {
        return options.selected();
    }

    public int getSelectedFlags(boolean[] on) {
        return options.flags(on);
    }

    public void setSelectedIndex(int i, boolean on) {
        options.select(i, on);
        changed();
    }

    public void setSelectedFlags(boolean[] on) {
        options.flags(on, true);
        changed();
    }

    public void setFitPolicy(int p) {
    }

    public int getFitPolicy() {
        return TEXT_WRAP_DEFAULT;
    }

    public void setFont(int i, Font f) {
        options.font(i, f);
    }

    public Font getFont(int i) {
        return options.font(i);
    }
}
