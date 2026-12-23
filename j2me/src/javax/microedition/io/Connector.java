package javax.microedition.io;

import java.io.IOException;

/**
 * Always refuses. A game's own connection would not be guarded like the
 * browser's, so it could give away the address that Tor hides.
 */
public class Connector {
    public static final int READ = 1;
    public static final int WRITE = 2;
    public static final int READ_WRITE = 3;

    private Connector() {
    }

    private static ConnectionNotFoundException off() {
        return new ConnectionNotFoundException("network is switched off for J2ME apps");
    }

    public static Connection open(String url) throws IOException {
        throw off();
    }

    public static Connection open(String url, int mode) throws IOException {
        throw off();
    }

    public static Connection open(String url, int mode, boolean timeouts) throws IOException {
        throw off();
    }

    public static java.io.InputStream openInputStream(String url) throws IOException {
        throw off();
    }

    public static java.io.DataInputStream openDataInputStream(String url) throws IOException {
        throw off();
    }

    public static java.io.OutputStream openOutputStream(String url) throws IOException {
        throw off();
    }

    public static java.io.DataOutputStream openDataOutputStream(String url) throws IOException {
        throw off();
    }
}
