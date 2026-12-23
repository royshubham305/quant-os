package java.lang;

public final class String implements Comparable<String>, CharSequence {
    public String() {
        set("");
    }

    public String(String s) {
        set(s);
    }

    public String(StringBuffer b) {
        set(b.toString());
    }

    public String(char[] c) {
        chars(c, 0, c.length);
    }

    public String(char[] c, int off, int n) {
        chars(c, off, n);
    }

    public String(byte[] b) {
        bytes(b, 0, b.length, null);
    }

    public String(byte[] b, int off, int n) {
        bytes(b, off, n, null);
    }

    public String(byte[] b, String enc) throws java.io.UnsupportedEncodingException {
        this(b, 0, b.length, enc);
    }

    public String(byte[] b, int off, int n, String enc) throws java.io.UnsupportedEncodingException {
        if (!bytes(b, off, n, enc)) throw new java.io.UnsupportedEncodingException(enc);
    }

    private native void set(String s);

    private native void chars(char[] c, int off, int n);

    private native boolean bytes(byte[] b, int off, int n, String enc);

    private native byte[] encode(String enc);

    public native int length();

    public native char charAt(int i);

    public native int hashCode();

    public native boolean equals(Object o);

    public native boolean equalsIgnoreCase(String s);

    public native int compareTo(String s);

    public native boolean startsWith(String s, int from);

    public boolean startsWith(String s) {
        return startsWith(s, 0);
    }

    public native boolean endsWith(String s);

    public int indexOf(int c) {
        return indexOf(c, 0);
    }

    public native int indexOf(int c, int from);

    public int indexOf(String s) {
        return indexOf(s, 0);
    }

    public native int indexOf(String s, int from);

    public int lastIndexOf(int c) {
        return lastIndexOf(c, length() - 1);
    }

    public native int lastIndexOf(int c, int from);

    public String substring(int from) {
        return substring(from, length());
    }

    public native String substring(int from, int to);

    public native String concat(String s);

    public native String replace(char a, char b);

    public native String toLowerCase();

    public native String toUpperCase();

    public native String trim();

    public native String intern();

    public native char[] toCharArray();

    public void getChars(int from, int to, char[] dst, int at) {
        System.arraycopy(substring(from, to).toCharArray(), 0, dst, at, to - from);
    }

    public byte[] getBytes() {
        return encode(null);
    }

    public byte[] getBytes(String enc) throws java.io.UnsupportedEncodingException {
        byte[] b = encode(enc);
        if (b == null) throw new java.io.UnsupportedEncodingException(enc);
        return b;
    }

    public boolean regionMatches(boolean ignoreCase, int at, String s, int sAt, int n) {
        if (at < 0 || sAt < 0 || at + n > length() || sAt + n > s.length()) return false;
        String a = substring(at, at + n), b = s.substring(sAt, sAt + n);
        return ignoreCase ? a.equalsIgnoreCase(b) : a.equals(b);
    }

    public String toString() {
        return this;
    }

    public static String valueOf(Object o) {
        return o == null ? "null" : o.toString();
    }

    public static String valueOf(char[] c) {
        return new String(c);
    }

    public static String valueOf(char[] c, int off, int n) {
        return new String(c, off, n);
    }

    public static String valueOf(boolean b) {
        return b ? "true" : "false";
    }

    public static native String valueOf(char c);

    public static native String valueOf(int i);

    public static native String valueOf(long l);

    public static native String valueOf(float f);

    public static native String valueOf(double d);
}
