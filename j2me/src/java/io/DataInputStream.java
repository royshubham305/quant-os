package java.io;

public class DataInputStream extends InputStream implements DataInput {
    protected InputStream in;

    public DataInputStream(InputStream in) {
        this.in = in;
    }

    public int read() throws IOException {
        return in.read();
    }

    public final int read(byte[] b) throws IOException {
        return in.read(b, 0, b.length);
    }

    public final int read(byte[] b, int off, int n) throws IOException {
        return in.read(b, off, n);
    }

    public long skip(long n) throws IOException {
        return in.skip(n);
    }

    public int available() throws IOException {
        return in.available();
    }

    public void close() throws IOException {
        in.close();
    }

    public void mark(int limit) {
        in.mark(limit);
    }

    public void reset() throws IOException {
        in.reset();
    }

    public boolean markSupported() {
        return in.markSupported();
    }

    public final void readFully(byte[] b) throws IOException {
        readFully(b, 0, b.length);
    }

    public final void readFully(byte[] b, int off, int n) throws IOException {
        while (n > 0) {
            int got = in.read(b, off, n);
            if (got < 0) throw new EOFException();
            off += got;
            n -= got;
        }
    }

    public final int skipBytes(int n) throws IOException {
        return (int) in.skip(n);
    }

    public final int readUnsignedByte() throws IOException {
        int c = in.read();
        if (c < 0) throw new EOFException();
        return c;
    }

    public final byte readByte() throws IOException {
        return (byte) readUnsignedByte();
    }

    public final boolean readBoolean() throws IOException {
        return readUnsignedByte() != 0;
    }

    public final int readUnsignedShort() throws IOException {
        int a = readUnsignedByte();
        return a << 8 | readUnsignedByte();
    }

    public final short readShort() throws IOException {
        return (short) readUnsignedShort();
    }

    public final char readChar() throws IOException {
        return (char) readUnsignedShort();
    }

    public final int readInt() throws IOException {
        int a = readUnsignedShort();
        return a << 16 | readUnsignedShort();
    }

    public final long readLong() throws IOException {
        long a = readInt();
        return a << 32 | readInt() & 0xffffffffL;
    }

    public final float readFloat() throws IOException {
        return Float.intBitsToFloat(readInt());
    }

    public final double readDouble() throws IOException {
        return Double.longBitsToDouble(readLong());
    }

    public final String readUTF() throws IOException {
        return readUTF(this);
    }

    public static final String readUTF(DataInput in) throws IOException {
        byte[] b = new byte[in.readUnsignedShort()];
        in.readFully(b);
        String s = decode(b);
        if (s == null) throw new UTFDataFormatException();
        return s;
    }

    private static native String decode(byte[] b);
}
