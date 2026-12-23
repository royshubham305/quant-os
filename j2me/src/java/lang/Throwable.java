package java.lang;

public class Throwable {
    private String message;

    public Throwable() {
        fill();
    }

    public Throwable(String message) {
        this.message = message;
        fill();
    }

    private native void fill();

    private native String trace();

    public String getMessage() {
        return message;
    }

    public String toString() {
        String m = getMessage();
        String n = getClass().getName();
        return m == null ? n : n + ": " + m;
    }

    public void printStackTrace() {
        System.err.println(toString() + trace());
    }
}
