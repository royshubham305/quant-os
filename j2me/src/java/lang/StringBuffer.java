package java.lang;

public final class StringBuffer extends TextBuffer implements CharSequence {
    public StringBuffer() {
        set("");
    }

    public StringBuffer(int capacity) {
        if (capacity < 0) throw new NegativeArraySizeException();
        set("");
    }

    public StringBuffer(String s) {
        set(s);
    }

    public StringBuffer append(Object v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuffer append(boolean v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuffer append(int v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuffer append(long v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuffer append(float v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuffer append(double v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuffer append(char[] v) {
        add(String.valueOf(v));
        return this;
    }

    public StringBuffer append(String v) {
        add(v == null ? "null" : v);
        return this;
    }

    public StringBuffer append(char v) {
        addChar(v);
        return this;
    }

    public StringBuffer append(char[] c, int off, int n) {
        add(new String(c, off, n));
        return this;
    }

    public StringBuffer insert(int at, Object v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuffer insert(int at, String v) {
        put(at, String.valueOf((Object) v));
        return this;
    }

    public StringBuffer insert(int at, boolean v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuffer insert(int at, char v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuffer insert(int at, int v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuffer insert(int at, long v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuffer insert(int at, float v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuffer insert(int at, double v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuffer insert(int at, char[] v) {
        put(at, String.valueOf(v));
        return this;
    }

    public StringBuffer delete(int from, int to) {
        cut(from, to);
        return this;
    }

    public StringBuffer deleteCharAt(int i) {
        cut(i, i + 1);
        return this;
    }

    public StringBuffer reverse() {
        turn();
        return this;
    }
}
