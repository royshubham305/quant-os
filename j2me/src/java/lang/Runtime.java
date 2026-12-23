package java.lang;

public class Runtime {
    private static final Runtime ONE = new Runtime();

    private Runtime() {
    }

    public static Runtime getRuntime() {
        return ONE;
    }

    /* Games use these only to decide how much to preload. */
    public long totalMemory() {
        return 32L << 20;
    }

    public long freeMemory() {
        return 24L << 20;
    }

    public void gc() {
    }

    public void exit(int code) {
        System.exit(code);
    }
}
