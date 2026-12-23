package java.io;

public class InputStreamReader extends Reader {
    private final InputStream in;
    private final boolean utf8;

    public InputStreamReader(InputStream in) {
        this.in = in;
        utf8 = false;
    }

    public InputStreamReader(InputStream in, String enc) throws UnsupportedEncodingException {
        this.in = in;
        new String(new byte[0], enc);
        utf8 = enc.toUpperCase().startsWith("UTF");
    }

    public int read() throws IOException {
        int c = in.read();
        if (!utf8 || c < 0x80) return c;
        if (c < 0xe0) return (c & 0x1f) << 6 | in.read() & 0x3f;
        int b = in.read() & 0x3f;
        return (c & 0x0f) << 12 | b << 6 | in.read() & 0x3f;
    }

    public int read(char[] c, int off, int n) throws IOException {
        int i = 0;
        for (; i < n; i++) {
            int v = read();
            if (v < 0) break;
            c[off + i] = (char) v;
        }
        return i == 0 && n > 0 ? -1 : i;
    }

    public boolean ready() throws IOException {
        return in.available() > 0;
    }

    public void close() throws IOException {
        in.close();
    }
}
