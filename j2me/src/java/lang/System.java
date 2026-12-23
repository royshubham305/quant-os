package java.lang;

public final class System {
    public static final java.io.PrintStream out = new java.io.PrintStream(new quant.Log());
    public static final java.io.PrintStream err = out;

    private System() {
    }

    public static native long currentTimeMillis();

    public static native void arraycopy(Object src, int at, Object dst, int to, int n);

    public static native int identityHashCode(Object o);

    public static native String getProperty(String name);

    public static void gc() {
    }

    public static void exit(int code) {
        throw new SecurityException("System.exit");
    }
}
