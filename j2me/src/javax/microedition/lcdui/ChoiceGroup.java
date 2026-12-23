package javax.microedition.lcdui;

public class ChoiceGroup extends Item implements Choice {
    private final Options options;

    public ChoiceGroup(String label, int type) {
        this(label, type, new String[0], null);
    }

    public ChoiceGroup(String label, int type, String[] texts, Image[] images) {
        super(label);
        if (type != EXCLUSIVE && type != MULTIPLE && type != POPUP) throw new IllegalArgumentException();
        options = new Options(type, texts, images);
    }

    void build(int id) {
        options.build(id, label);
    }

    boolean event(int b, String text) {
        int i = b >> 1;
        if (i < 0 || i >= size()) return false;
        options.select(i, (b & 1) != 0);
        return true;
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
