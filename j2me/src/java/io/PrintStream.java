package java.io;

public class PrintStream extends OutputStream {
    private final OutputStream out;

    public PrintStream(OutputStream out) {
        this.out = out;
    }

    public void write(int b) {
        try {
            out.write(b);
        } catch (IOException e) {
            /* PrintStream never throws */
        }
    }

    public void write(byte[] b, int off, int n) {
        for (int i = 0; i < n; i++) write(b[off + i]);
    }

    public void flush() {
    }

    public void close() {
    }

    public boolean checkError() {
        return false;
    }

    public void print(String s) {
        byte[] b = String.valueOf((Object) s).getBytes();
        write(b, 0, b.length);
    }

    public void print(Object o) {
        print(String.valueOf(o));
    }

    public void print(char[] c) {
        print(new String(c));
    }

    public void print(boolean v) {
        print(String.valueOf(v));
    }

    public void print(char v) {
        print(String.valueOf(v));
    }

    public void print(int v) {
        print(String.valueOf(v));
    }

    public void print(long v) {
        print(String.valueOf(v));
    }

    public void print(float v) {
        print(String.valueOf(v));
    }

    public void print(double v) {
        print(String.valueOf(v));
    }

    public void println() {
        write('\n');
    }

    public void println(String s) {
        print(s);
        println();
    }

    public void println(Object o) {
        println(String.valueOf(o));
    }

    public void println(char[] c) {
        println(new String(c));
    }

    public void println(boolean v) {
        println(String.valueOf(v));
    }

    public void println(char v) {
        println(String.valueOf(v));
    }

    public void println(int v) {
        println(String.valueOf(v));
    }

    public void println(long v) {
        println(String.valueOf(v));
    }

    public void println(float v) {
        println(String.valueOf(v));
    }

    public void println(double v) {
        println(String.valueOf(v));
    }
}
