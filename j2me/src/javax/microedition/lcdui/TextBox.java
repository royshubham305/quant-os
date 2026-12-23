package javax.microedition.lcdui;

public class TextBox extends Screen {
    private final TextField field;

    public TextBox(String title, String text, int max, int constraints) {
        this.title = title;
        field = new TextField(null, text, max, constraints);
        field.owner = this;
    }

    int kind() {
        return 4;
    }

    void build() {
        field.build(0);
    }

    void event(int type, int a, int b) {
        if (type == Display.ITEM) field.typed(quant.Main.text());
        else super.event(type, a, b);
    }

    public String getString() {
        return field.getString();
    }

    public void setString(String s) {
        field.setString(s);
    }

    public int getChars(char[] c) {
        return field.getChars(c);
    }

    public void setChars(char[] c, int off, int n) {
        field.setChars(c, off, n);
    }

    public void insert(String s, int at) {
        field.insert(s, at);
    }

    public void insert(char[] c, int off, int n, int at) {
        field.insert(c, off, n, at);
    }

    public void delete(int off, int n) {
        field.delete(off, n);
    }

    public int size() {
        return field.size();
    }

    public int getMaxSize() {
        return field.getMaxSize();
    }

    public int setMaxSize(int n) {
        return field.setMaxSize(n);
    }

    public int getCaretPosition() {
        return field.getCaretPosition();
    }

    public int getConstraints() {
        return field.getConstraints();
    }

    public void setConstraints(int c) {
        field.setConstraints(c);
    }

    public void setInitialInputMode(String s) {
    }
}
