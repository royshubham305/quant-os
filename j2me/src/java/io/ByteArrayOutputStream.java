package java.io;

public class ByteArrayOutputStream extends OutputStream {
    protected byte[] buf;
    protected int count;

    public ByteArrayOutputStream() {
        this(32);
    }

    public ByteArrayOutputStream(int size) {
        buf = new byte[Math.max(size, 1)];
    }

    private void room(int n) {
        if (count + n <= buf.length) return;
        byte[] b = new byte[Math.max(buf.length * 2, count + n)];
        System.arraycopy(buf, 0, b, 0, count);
        buf = b;
    }

    public synchronized void write(int b) {
        room(1);
        buf[count++] = (byte) b;
    }

    public synchronized void write(byte[] b, int off, int n) {
        room(n);
        System.arraycopy(b, off, buf, count, n);
        count += n;
    }

    public synchronized void reset() {
        count = 0;
    }

    public synchronized byte[] toByteArray() {
        byte[] b = new byte[count];
        System.arraycopy(buf, 0, b, 0, count);
        return b;
    }

    public int size() {
        return count;
    }

    public String toString() {
        return new String(buf, 0, count);
    }
}
