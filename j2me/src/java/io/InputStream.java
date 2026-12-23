package java.io;

public abstract class InputStream implements AutoCloseable {
    public abstract int read() throws IOException;

    public int read(byte[] b) throws IOException {
        return read(b, 0, b.length);
    }

    public int read(byte[] b, int off, int n) throws IOException {
        if (off < 0 || n < 0 || off + n > b.length) throw new IndexOutOfBoundsException();
        if (n == 0) return 0;
        int c = read();
        if (c < 0) return -1;
        b[off] = (byte) c;
        int i = 1;
        for (; i < n; i++) {
            c = read();
            if (c < 0) break;
            b[off + i] = (byte) c;
        }
        return i;
    }

    public long skip(long n) throws IOException {
        long left = n;
        while (left > 0 && read() >= 0) left--;
        return n - left;
    }

    public int available() throws IOException {
        return 0;
    }

    public void close() throws IOException {
    }

    public synchronized void mark(int limit) {
    }

    public synchronized void reset() throws IOException {
        throw new IOException("mark not supported");
    }

    public boolean markSupported() {
        return false;
    }
}
