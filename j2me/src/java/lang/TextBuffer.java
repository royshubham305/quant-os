package java.lang;

/** The text of StringBuffer and StringBuilder, kept by the interpreter. */
abstract class TextBuffer {
    native void set(String s);

    native void add(String s);

    native void addChar(char c);

    native void put(int at, String s);

    native void cut(int from, int to);

    native void turn();

    public native int length();

    public native char charAt(int i);

    public native void setCharAt(int i, char c);

    public native void setLength(int n);

    public native int capacity();

    public native String toString();

    public void ensureCapacity(int n) {
    }

    public void getChars(int from, int to, char[] dst, int at) {
        toString().getChars(from, to, dst, at);
    }
}
