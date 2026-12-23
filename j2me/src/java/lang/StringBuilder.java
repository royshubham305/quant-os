package java.lang;

public final class StringBuilder extends TextBuffer implements CharSequence {
    public StringBuilder() {
        set("");
    }

    public StringBuilder(int capacity) {
        if (capacity < 0) throw new NegativeArraySizeException();
        set("");
    }

    public StringBuilder(String s) {
        set(s);
    }

    public StringBuilder append(Object v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuilder append(boolean v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuilder append(int v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuilder append(long v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuilder append(float v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuilder append(double v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuilder append(char[] v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuilder append(String v) {
        add(v == null ? "null" : v);
        return this;
    }

    public StringBuilder append(char v) {
        addChar(v);
        return this;
    }

    public StringBuilder append(char[] c, int off, int n) {
        add(new String(c, off, n));
        return this;
    }

    public StringBuilder insert(int at, Object v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuilder insert(int at, String v) {
        put(at, String.valueOf((Object) v));
        return this;
    }

    public StringBuilder insert(int at, boolean v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuilder insert(int at, char v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuilder insert(int at, int v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuilder insert(int at, long v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuilder insert(int at, float v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuilder insert(int at, double v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuilder insert(int at, char[] v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuilder delete(int from, int to) {
        cut(from, to);
        return this;
    }

    public StringBuilder deleteCharAt(int i) {
        cut(i, i + 1);
        return this;
    }

    public StringBuilder reverse() {
        turn();
        return this;
    }
}
