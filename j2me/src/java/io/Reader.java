package java.io;

public abstract class Reader implements AutoCloseable {
    protected Object lock = this;

    protected Reader() {
    }

    protected Reader(Object lock) {
        this.lock = lock;
    }

    public int read() throws IOException {
        char[] c = new char[1];
        return read(c, 0, 1) < 0 ? -1 : c[0];
    }

    public int read(char[] c) throws IOException {
        return read(c, 0, c.length);
    }

    public abstract int read(char[] c, int off, int n) throws IOException;

    public long skip(long n) throws IOException {
        long left = n;
        while (left > 0 && read() >= 0) left--;
        return n - left;
    }

    public boolean ready() throws IOException {
        return false;
    }

    public boolean markSupported() {
        return false;
    }

    public void mark(int limit) throws IOException {
        throw new IOException("mark not supported");
    }

    public void reset() throws IOException {
        throw new IOException("reset not supported");
    }

    public abstract void close() throws IOException;
}
