package javax.microedition.lcdui;

public class TextField extends Item {
    public static final int ANY = 0;
    public static final int EMAILADDR = 1;
    public static final int NUMERIC = 2;
    public static final int PHONENUMBER = 3;
    public static final int URL = 4;
    public static final int DECIMAL = 5;
    public static final int CONSTRAINT_MASK = 0xffff;
    public static final int PASSWORD = 0x10000;
    public static final int UNEDITABLE = 0x20000;
    public static final int SENSITIVE = 0x40000;
    public static final int NON_PREDICTIVE = 0x80000;
    public static final int INITIAL_CAPS_WORD = 0x100000;
    public static final int INITIAL_CAPS_SENTENCE = 0x200000;
    private String text;
    private int max;
    private int constraints;

    public TextField(String label, String text, int max, int constraints) {
        super(label);
        if (max <= 0) throw new IllegalArgumentException();
        this.max = max;
        this.constraints = constraints;
        put(text);
    }

    private void put(String s) {
        if (s == null) s = "";
        if (s.length() > max) throw new IllegalArgumentException();
        text = s;
    }

    void build(int id) {
        quant.Ui.field(id, label, text, max, constraints);
    }

    void typed(String s) {
        text = s.length() > max ? s.substring(0, max) : s;
    }

    boolean event(int value, String s) {
        typed(s);
        return true;
    }

    public String getString() {
        return text;
    }

    public void setString(String s) {
        put(s);
        changed();
    }

    public int getChars(char[] c) {
        text.getChars(0, text.length(), c, 0);
        return text.length();
    }

    public void setChars(char[] c, int off, int n) {
        setString(c == null ? "" : new String(c, off, n));
    }

    public void insert(String s, int at) {
        setString(new StringBuffer(text).insert(Math.max(0, Math.min(at, text.length())), s).toString());
    }

    public void insert(char[] c, int off, int n, int at) {
        insert(new String(c, off, n), at);
    }

    public void delete(int off, int n) {
        setString(new StringBuffer(text).delete(off, off + n).toString());
    }

    public int size() {
        return text.length();
    }

    public int getMaxSize() {
        return max;
    }

    public int setMaxSize(int n) {
        if (n <= 0) throw new IllegalArgumentException();
        max = n;
        typed(text);
        changed();
        return n;
    }

    public int getCaretPosition() {
        return text.length();
    }

    public int getConstraints() {
        return constraints;
    }

    public void setConstraints(int c) {
        constraints = c;
        changed();
    }

    public void setInitialInputMode(String s) {
    }
}
