package java.io;

public class OutputStreamWriter extends Writer {
    private final OutputStream out;
    private final String enc;

    public OutputStreamWriter(OutputStream out) {
        this.out = out;
        enc = null;
    }

    public OutputStreamWriter(OutputStream out, String enc) throws UnsupportedEncodingException {
        "".getBytes(enc);
        this.out = out;
        this.enc = enc;
    }

    public void write(char[] c, int off, int n) throws IOException {
        String s = new String(c, off, n);
        out.write(enc == null ? s.getBytes() : s.getBytes(enc));
    }

    public void flush() throws IOException {
        out.flush();
    }

    public void close() throws IOException {
        out.close();
    }
}
