package quant;

/** System.out: whole lines go to the page's console. */
public final class Log extends java.io.OutputStream {
    private final StringBuffer line = new StringBuffer();

    private static native void write(String line);

    public synchronized void write(int b) {
        if (b == '\n') {
            write(line.toString());
            line.setLength(0);
        } else if (b != '\r') {
            line.append((char) (b & 0xff));
        }
    }
}
